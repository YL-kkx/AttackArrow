package com.ylkkx.attackarrow;

import com.ylkkx.attackarrow.ArrowState;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * AttackArrow 主类。
 *
 * <p>mod_id / mod_name / version 由 tags.properties 在构建期注入生成的 {@code Tags} 常量提供，
 * 避免硬编码版本号。</p>
 *
 * <p>主类不做任何注册，全部逻辑在 Mixin 里（见文档 5.1 / 5.4）。
 * 它只承担一件事：开服自检 ArrowHitMixin 是否真的把 ArrowState 混进了 EntityArrow。</p>
 */
@Mod(
        modid = Tags.MOD_ID,
        name = Tags.MOD_NAME,
        version = Tags.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        acceptableRemoteVersions = "*"
)
public class AttackArrowMod {

    /** 日志器（阿里巴巴规范：统一走 logger，禁止 System.out）。 */
    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_ID);

    public AttackArrowMod() {
        // 自检：EntityArrow 是否真的被 ArrowHitMixin 混入了 ArrowState。
        // 为 false 说明 mixins 数组漏写 ArrowHitMixin、或该 Mixin 没应用 —— 此时砍箭功能等于没做。
        if (!ArrowState.class.isAssignableFrom(EntityArrow.class)) {
            LOGGER.error("[AttackArrow] ArrowHitMixin 未生效：EntityArrow 未实现 ArrowState，砍箭功能将不可用");
        }
    }
}
