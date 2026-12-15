1.1.11修复及新适配更新
(Forge1.20.1/NeoForge1.21.1/Fabric1.21.1)

- 飞行控制键位完全自定义：俯仰 / 滚转 / 偏航 / 油门四轴均可改绑键盘键、鼠标键（含侧键）和滚轮，每轴可指定鼠标 X / Y 轴并支持反转；默认保持原操作，只对巡航及以后阶段生效，悬浮仍是原版创造飞操作（控制面板第二页新增「飞行控制」区）
- 航迹云多人联机持久化：迟到云团保留真实年龄，观察者端不再提前消失，并按飞行者设置的时长保留
- 控制面板第三页新增「航迹云持续时间」滑块（20~300 秒，默认 90 秒），该页支持滚动
- 修复高速急停后航迹云断成一块一块的问题
- 修复落地后再次起飞按 BOOST 时天上原有航迹云瞬间消失的问题
- 修复第一人称手部模型挡不住航迹云的问题（含光影）
- 修复 Forge / NeoForge 无光影下航迹云盖住玩家模型和喷气背包、偶尔整条看不见的问题
- 修复 Fabric 无光影下落地后 / 离远了航迹云看不见、玩家模型和喷气背包挡不住的问题，以及光影下远处航迹云被裁掉的问题
- 修复飞行中 FOV 一突一突的问题
- 修复 OVERDRIVE 蓄力阶段玩家模型有多层渲染（YSM 模型、盔甲、披风、附魔光效等）时抛出「Not building!」导致游戏崩溃的问题
- 修复 1.21.1 穿戴马赫核心后重锤砸击与「风暴」附魔失效的问题
- 修复控制面板第二页滚动时底部页脚和右侧滚动条跟着内容上移、顶出面板边框的问题
- 边界跃迁（WARP）默认关闭：首次进入创造模式会强制关闭一次，之后手动打开才生效
- 音效总开关现在也会关掉喷气背包构建 / 收起音效和喷气发动机的声音
- 默认特效位置按当前调好的坐标更新（喷气背包、尾焰、超音速气流、蓄力光球）
- 生存模式巡航升级（MK-I→MK-II）需要携带鞘翅，取消升级的飞行里程要求
- 版本声明收紧

1.1.11 Fix & Adaptation Update
(Forge 1.20.1 / NeoForge 1.21.1 / Fabric 1.21.1)

- Flight controls are now fully rebindable: pitch / roll / yaw / throttle can each be bound to keyboard keys, mouse buttons (side buttons included) and scroll-wheel notches, and each axis can use mouse X / Y (invertible); defaults keep the original controls, the bindings apply from cruise upward only, and hover stays on the vanilla creative-flight controls (new Flight Controls section on control panel page two)
- Contrail persistence in multiplayer: late batches keep their real age, no longer disappear early for observers, and are kept for the duration set by the pilot
- Added a Contrail Duration slider (20~300 s, default 90 s) on page three of the control panel; the page now scrolls
- Fixed the contrail breaking into pieces after a high-speed stop
- Fixed the old contrail disappearing the moment BOOST is pressed again after landing and taking off
- Fixed the first-person hand model not blocking the contrail (including under shaders)
- Fixed Forge / NeoForge contrails covering the player model and jetpack and occasionally vanishing completely without shaders
- Fixed Fabric contrails being invisible after landing / at distance and not blocked by the player model or jetpack without shaders, and the far end being clipped under shaders
- Fixed the jerky / pulsing FOV in flight
- Fixed the "Not building!" crash during the OVERDRIVE charge when the player model renders multiple layers (YSM model, armor, cape, glint, etc.)
- Fixed the mace smash and Wind Burst enchantment not working while wearing a Mach core on 1.21.1
- Fixed the page-two footer and scrollbar moving up with the content and sticking out of the panel frame while scrolling
- Border jump (WARP) is now off by default: it is forced off once on the first entry into Creative mode, and only runs when manually turned on afterwards
- The master sound switch now also turns off the jetpack build / stow sounds and the jet engine sound
- Default effect positions updated to the current tuned coordinates (jetpack, afterburner, supersonic airflow, charge orbs)
- The survival cruise upgrade (MK-I -> MK-II) now requires an elytra, and the flight mileage requirement for upgrades is removed
- Version range tightened
