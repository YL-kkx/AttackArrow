# AttackArrow

Minecraft 1.12.2 · Forge · 客户端 & 服务端 / Client & Server

让飞行中的箭可被近战攻击 / Hit arrows in mid-flight with melee attacks.

## 简介 / About

在原版 1.12.2 中，玩家无法用近战武器打到飞行中的箭。AttackArrow 补上了这一交互。

In vanilla 1.12.2, players cannot hit arrows that are in flight with melee weapons. AttackArrow fills this gap.

- 用剑等武器击中仍在飞行的箭，箭会顺着攻击方向被格挡弹开，不会射中你
- 格挡伴随粒子与抖动反馈
- 判定在服务端权威完成，攻击距离校验与原版一致
- 「箭打箭」可通过配置开关

- Strike an arrow that is still flying with a sword or similar weapon; it is parried along your attack direction instead of hitting you
- The parry comes with particle and shake feedback
- The check is authoritative server-side with vanilla-consistent reach validation
- Arrow-vs-arrow can be toggled via config