package com.ylkkx.attackarrow.mixin;

import com.ylkkx.attackarrow.ArrowState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class ArrowGateMixin {

    /** 判定「仍在飞行」的最小速度平方，避免悬停（速度≈0）的箭仍被准星吸附。 */
    private static final double MIN_FLYING_SPEED_SQ = 1.0E-4D;

    /** 命中盒外扩尺寸：箭自身 AABB 约 0.5 格，外扩 0.25F 后约 1.0 格见方。 */
    private static final float COLLISION_BORDER_SIZE = 0.25F;

    /** 偏转计算时允许的最小位移长度，低于此值视为重合（避免除零）。 */
    private static final double MIN_LENGTH = 1.0E-4D;

    /** 偏转后的最小速度。 */
    private static final double MIN_DEFLECT_SPEED = 0.3D;

    /** 偏转后的垂直分量系数（垂直方向减半，飞得更「平」）。 */
    private static final double DEFLECT_VERTICAL_RATIO = 0.5D;

    /** 偏转后的垂直抬升量（格）。 */
    private static final double DEFLECT_LIFT = 0.1D;

    /** 受击抖动计时（tick），沿用原版箭落地时的 7。 */
    private static final int SHAKE_TICKS = 7;

    /** 粒子数量。 */
    private static final int PARTICLE_COUNT = 8;

    /** 粒子随机散布半径（格）。 */
    private static final double PARTICLE_SPREAD = 0.3D;

    /** ① 让准星能选中「仍在飞行」的箭；插地或已死亡的箭恢复默认（不可选）。 */
    @Inject(method = "canBeCollidedWith", at = @At("HEAD"), cancellable = true)
    private void attackarrow$canBeCollidedWith(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof EntityArrow)) {
            return;
        }
        if (!(self instanceof ArrowState)) {
            return; // ArrowHitMixin 未生效（例如 mixins 数组漏写该类）时不强转，保持 vanilla 行为
        }
        if (self.isDead || ((ArrowState) self).attackarrow$inGround()) {
            cir.setReturnValue(false);
            return;
        }
        double speedSq = self.motionX * self.motionX + self.motionY * self.motionY
                + self.motionZ * self.motionZ;
        cir.setReturnValue(speedSq > MIN_FLYING_SPEED_SQ);
    }

    /** ② 命中盒外扩（仅箭；其余实体保持 0.0F）。 */
    @Inject(method = "getCollisionBorderSize", at = @At("HEAD"), cancellable = true)
    private void attackarrow$getCollisionBorderSize(CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof EntityArrow)) {
            return;
        }
        cir.setReturnValue(COLLISION_BORDER_SIZE);
    }

    /** ③ 真正的受击逻辑：沿「攻击者 → 箭」方向重新给速度，返回 true 才算打到了。 */
    @Inject(method = "attackEntityFrom", at = @At("HEAD"), cancellable = true)
    private void attackarrow$attackEntityFrom(DamageSource source, float amount,
                                              CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof EntityArrow)) {
            return;
        }
        if (!(self instanceof ArrowState)) {
            return; // 同上：接口缺失时直接放行，交给 vanilla 的 Entity.attackEntityFrom
        }
        if (self.isDead || ((ArrowState) self).attackarrow$inGround()
                || self.isEntityInvulnerable(source)) {
            cir.setReturnValue(false);
            return;
        }
        Entity attacker = source.getTrueSource();
        if (!(attacker instanceof EntityLivingBase)) {
            return;
        }
        // ④ DamageSource 白名单：只有「玩家近战(player) / 生物近战直伤(mob) / 箭(arrow)」触发偏转，其余交回 vanilla。
        //   这里有两道判定，缺一不可：
        //   (a) 先排除 EntityDamageSourceIndirect（间接伤害），但必须放行 "arrow"：
        //       causeIndirectDamage 造出来的类型字符串是 "mob"（DamageSource.java:59-62），
        //       潜影弹（EntityShulkerBullet.java:410）、羊驼唾沫（EntityLlamaSpit.java:225）都是这种
        //       indirect "mob"——只比字符串会把它们当成「生物近战」，把飞行中的箭打飞。
        //       而 causeArrowDamage 造的同样是 EntityDamageSourceIndirect（DamageSource.java:75-78），
        //       所以 "arrow" 必须豁免，否则 6.1 的「箭打箭」玩法失效。
        //   (b) 再按字符串白名单过滤：TNT（explosion.player）、雪球/蛋/珍珠（thrown）、
        //       火球（fireball）、魔法（magic）等一律交回 vanilla。
        //   兜不住的一种：EntityWitherSkull.java:93 用的是 causeMobDamage（直伤 "mob"，不是 indirect），
        //   凋灵之首撞上飞行中的箭仍会触发偏转；要排除得再加 immediateSource 判定，本版不做。
        String type = source.getDamageType();
        if (source instanceof EntityDamageSourceIndirect && !"arrow".equals(type)) {
            return; // 间接投掷物 / 间接 mob 伤害：不 cancel，走 vanilla Entity.attackEntityFrom
        }
        if (!"player".equals(type) && !"mob".equals(type) && !"arrow".equals(type)) {
            return; // 不 cancel：走 vanilla Entity.attackEntityFrom
        }
        // ⑤ 边界：EntitySpectralArrow 是 EntityArrow 的子类，同样被本方案放开——可被砍偏；
        //   它被砍偏后若命中玩家/生物，自己的 arrowHit 照样生效（光谱箭附加 GLOWING，EntitySpectralArrow.java:50-55；
        //   药箭则是其 NBT 里携带的任意药水效果）。要排除光谱箭，就在这里加：
        //   if (self instanceof EntitySpectralArrow) { return; }
        //   （需 import net.minecraft.entity.projectile.EntitySpectralArrow）
        double dx = self.posX - attacker.posX;
        double dy = self.posY - attacker.posY;
        double dz = self.posZ - attacker.posZ;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < MIN_LENGTH) {
            return; // 与攻击者完全重合的退化情况交回 vanilla，不做偏转
        }

        // 偏转速度取箭当前速度，但不低于最小偏转速度，避免低速箭被推成静止。
        double speed = Math.max(Math.sqrt(self.motionX * self.motionX
                + self.motionY * self.motionY
                + self.motionZ * self.motionZ), MIN_DEFLECT_SPEED);

        // 水平方向兜底（本段的核心）：箭几乎位于攻击者正上 / 正下方时，水平分量会退化为 0，
        // 若此时不给一个确定的「远离」方向，箭会保留原来指向攻击者的 motion 直接砸回射手
        // （射手免疫只在前 5 tick，EntityArrow.java:511，之后照样会命中射手本体）。
        // 兜底顺序：真实水平分量 → 攻击者朝向的水平分量取反 → 随机方向。
        // 注意 dirX / dirZ 在三个分支里都必须被赋值，不能写成「条件成立才赋值」。
        double hLen = Math.sqrt(dx * dx + dz * dz);
        double dirX;
        double dirZ;
        if (hLen > MIN_LENGTH) {
            dirX = dx / hLen;
            dirZ = dz / hLen;
        } else {
            Vec3d look = attacker.getLookVec();
            double lh = Math.sqrt(look.x * look.x + look.z * look.z);
            if (lh > MIN_LENGTH) {
                dirX = -look.x / lh;
                dirZ = -look.z / lh;
            } else {
                dirX = self.world.rand.nextDouble() * 2.0D - 1.0D;
                dirZ = self.world.rand.nextDouble() * 2.0D - 1.0D;
            }
        }

        self.motionX = dirX * speed;
        self.motionZ = dirZ * speed;
        self.motionY = Math.min(dy / len * speed * DEFLECT_VERTICAL_RATIO, 0.5D * speed) + DEFLECT_LIFT;
        // 下面这行是功能必需项，不是可选项：箭走的是 `EntityTracker` 的 20 tick 低频位置同步，
        // 唯一能让客户端立刻看到偏转的通道就是 velocityChanged（见 7 节与 EntityTrackerEntry.java:317-321）。
        self.velocityChanged = true;
        ((ArrowState) self).attackarrow$setShake(SHAKE_TICKS);

        // 音效：这里按 5.1.3 的「做法一」处理——本方法不自己播音，交给 vanilla 的打击音
        // （ENTITY_PLAYER_ATTACK_STRONG / WEAK，EntityPlayer:1500-1510）。
        // 想改用「做法二 / 三」时，恢复下面注释掉的 else 分支即可（SoundEvents / SoundCategory 两个 import 随之保留）。
        // else {
        //     self.world.playSound(null, self.posX, self.posY, self.posZ,
        //             SoundEvents.ENTITY_ARROW_HIT, SoundCategory.NEUTRAL, 1.0F, 1.2F);
        // }
        if (self.world.isRemote) {
            for (int i = 0; i < PARTICLE_COUNT; i++) {
                self.world.spawnParticle(EnumParticleTypes.CRIT,
                        self.posX + self.world.rand.nextGaussian() * PARTICLE_SPREAD,
                        self.posY + self.world.rand.nextGaussian() * PARTICLE_SPREAD,
                        self.posZ + self.world.rand.nextGaussian() * PARTICLE_SPREAD,
                        0.0D, 0.0D, 0.0D);
            }
        }
        cir.setReturnValue(true);
    }
}
