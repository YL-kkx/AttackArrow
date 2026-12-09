package com.ylkkx.attackarrow.mixin;

import com.ylkkx.attackarrow.ArrowState;
import com.ylkkx.attackarrow.config.AttackArrowConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityArrow.class)
public abstract class ArrowHitMixin implements ArrowState {

    /** EntityArrow 的 protected 字段（源码第 55 行），只能 @Shadow。 */
    @Shadow
    protected boolean inGround;

    /** arrowShake 在 EntityArrow 里是 public int（源码第 60 行）。 */
    @Shadow
    public int arrowShake;

    /** 第二道门：插地的箭不可被攻击，飞行中的箭放行。 */
    @Inject(method = "canBeAttackedWithItem", at = @At("HEAD"), cancellable = true)
    private void attackarrow$attackableArrow(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(!this.inGround);
    }

    @Override
    public boolean attackarrow$inGround() {
        return this.inGround;
    }

    @Override
    public void attackarrow$setShake(int ticks) {
        this.arrowShake = ticks;
    }

    /**
     * 箭打箭的总开关（见文档 6.1）：findEntityOnPath 返回 null 等价于「这条轨迹上没有命中任何实体」，
     * 箭会直接穿过去；只能在这里过滤，不能在 attackEntityFrom 里 return false（那会走进反弹分支）。
     */
    @Inject(method = "findEntityOnPath", at = @At("RETURN"), cancellable = true)
    private void attackarrow$filterArrowTarget(Vec3d start, Vec3d end, CallbackInfoReturnable<Entity> cir) {
        Entity hit = cir.getReturnValue();
        if (!AttackArrowConfig.enableArrowVsArrow && hit instanceof EntityArrow) {
            cir.setReturnValue(null);
        }
    }
}
