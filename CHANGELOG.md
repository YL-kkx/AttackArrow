# Changelog

## [Unreleased]

### Added
- 初始化 AttackArrow 空骨架（modid `attackarrow`，包 `com.ylkkx.attackarrow`）
  - `AttackArrowMod`：`@Mod(Tags.MOD_ID)` 注册 + Log4j 日志器，无 proxy、无事件总线注册
  - `mixin/ArrowGateMixin`：`@Mixin(Entity.class)` 空骨架类，为后续 Entity 层准入注入预留
  - 资源：`mcmod.info`（`dependencies: []`）、`pack.mcmeta`、`mixins.attackarrow.json`、`assets/attackarrow/lang/{en_us,zh_cn}.lang`
- 构建：沿用 ForgeDevEnv 模板（Gradle 9.7.0 + RetroFuturaGradle 2.0.3），`gradlew build` 通过
