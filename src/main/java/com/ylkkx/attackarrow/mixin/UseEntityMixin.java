package com.ylkkx.attackarrow.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.CPacketUseEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(NetHandlerPlayServer.class)
public abstract class UseEntityMixin {

    /** 原版阈值：目标可见时允许的最大距离平方（6.0 格的平方，NetHandlerPlayServer.java:1113）。 */
    private static final double MAX_DIST_SQ_VISIBLE = 36.0D;

    /** 原版阈值：目标不可见时允许的最大距离平方（3.0 格的平方，NetHandlerPlayServer.java:1117）。 */
    private static final double MAX_DIST_SQ_HIDDEN = 9.0D;

    /** 服务端玩家实例：NetHandlerPlayServer 的 public 字段（源码第 129 行），用 @Shadow 拿。 */
    @Shadow
    public EntityPlayerMP player;

    /**
     * 在「实体解析」处截胡：砍箭场景由本方法完成攻击，并把解析结果置空，
     * 使随后的 {@code if (entity != null)} 整块不成立（既不 disconnect，也不会重复攻击一次）。
     *
     * <p>为什么用 {@code @Redirect} 而不是 {@code @Inject(HEAD)}：
     * {@code processUseEntity} 由 {@code PacketThreadUtil} 调度到主线程执行，
     * 本方法天然就在主线程；{@code @Inject(HEAD)} 若想抢在解析之前，需自己
     * {@code server.addScheduledTask(...)}，容易把时序搞乱。</p>
     *
     * @param packetIn 原始封包（@Redirect 的第一个参数是调用接收者）
     * @param worldIn  原始的 {@code getEntityFromWorld} 传参
     * @return 放行时返回原实体；砍箭已处理完则返回 {@code null}
     */
    @Redirect(
            method = "processUseEntity",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/play/client/CPacketUseEntity;"
                            + "getEntityFromWorld(Lnet/minecraft/world/World;)Lnet/minecraft/entity/Entity;"))
    private Entity attackarrow$resolveAttackTarget(CPacketUseEntity packetIn, World worldIn) {
        Entity target = packetIn.getEntityFromWorld(worldIn);
        // 非「砍箭」：原样返回，服务端后续逻辑（含各类黑名单）保持不变
        if (!(target instanceof EntityArrow) || packetIn.getAction() != CPacketUseEntity.Action.ATTACK) {
            return target;
        }
        EntityPlayerMP serverPlayer = this.player;
        // 合法性与原版一致：可见 6 格、不可见 3 格，用平方比较避免开方
        double maxDistSq = serverPlayer.canEntityBeSeen(target)
                ? MAX_DIST_SQ_VISIBLE : MAX_DIST_SQ_HIDDEN;
        if (serverPlayer.getDistanceSq(target) >= maxDistSq) {
            // 距离不合法（作弊/延迟预测）：静默丢弃，不踢人也不执行攻击
            return null;
        }
        // 走原版入口：canBeAttackedWithItem / hitByEntity / attackEntityFrom 四件套全部生效
        // 注意 markPlayerActive() 已由原版在 :1108 无条件调用，这里不必重复
        serverPlayer.attackTargetEntityWithCurrentItem(target);
        return null;
    }
}
