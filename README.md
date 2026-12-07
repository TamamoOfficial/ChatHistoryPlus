# Chat History Plus

Minecraft **1.21.1** 的 NeoForge 客户端模组：突破原版聊天记录上限，并让聊天滚动条真正可拖动。

## 原版的问题

`ChatComponent` 有三个互不相干的 100 上限：

| 缓冲区 | 字段 | 上限位置 | 存什么 |
|---|---|---|---|
| 原始消息 | `allMessages` | `addMessageToQueue` | 每条消息一条 |
| 显示行 | `trimmedMessages` | `addMessageToDisplayQueue` | **换行后**每行一条 |
| 输入历史 | `recentChat` | `addRecentChat` | ↑ 键翻的历史 |

第二个才是真正的瓶颈，因为它按**换行后的行数**算，不按消息条数。一条多行的系统消息能吃掉三四个格子，所以你实际能翻到的往往只有二三十条，不是 100 条。

另外滚动条是纯装饰的。`ChatScreen.mouseClicked` 把点击依次交给 `handleChatQueueClicked`（延迟消息条）和输入框，没有任何代码检查滚动条位置，所以它看着能拖，其实拖不动。

## 功能

- **提高上限**：三个缓冲区都可配置，默认 2000 条 / 4000 行 / 500 条输入历史
- **可拖滚动条**：原版 2px 细条换成 6px 可抓取的条，左右各 3px 容差，拖动时高亮
- **滚轮步长可调**：原版写死 `delta * 7`，100 行够用，4000 行太慢。Shift+滚轮保留原版单行行为
- **可选：断线保留历史**：`Gui.onDisconnected` 会调 `clearMessages(true)` 一并清空，默认关闭以免改变原版行为

## 配置

首次启动生成 `config/chathistoryplus-client.properties`，改完**重启**生效。

```properties
maxMessages=2000          # 原始消息，100-20000
maxLines=4000             # 显示行，100-40000，这才是实际能翻的量
maxInputHistory=500       # ↑ 键历史，100-2000
draggableScrollbar=true   # 可拖滚动条
scrollSpeed=7             # 每格滚轮行数，7 就是原版
keepHistoryOnDisconnect=false
```

数值会自动钳制，写错也不会把内存吃爆。

## 安装

纯客户端，放进 `mods` 即可，服务端不用装，进别人的服也能用。

**一个限制**：客户端只能显示服务器发给过它的消息。你进服之前的历史在客户端根本不存在，客户端模组救不回来。

## 实现

三个 mixin，不额外依赖 MixinExtras。

`ChatComponentCapMixin` 用 `@ModifyConstant` 改三处上限。这三个方法各自只含一个 `bipush 100`，所以匹配无歧义，修剪循环本身仍是原版代码：

```java
@ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100), require = 1)
private int chathistoryplus$maxMessages(int original)
{
    return ChatHistoryConfig.maxMessages();
}
```

`ChatComponentScrollMixin` 在 `render` 的 `TAIL` 叠加绘制自己的条，覆盖在原版之上，而不是重写那 ~900 字节、每个版本都会变的绘制代码。绘制和命中测试共用同一个几何计算，不会算偏。

两个维护时的关键点：

- **坐标系**：`render` 先 `scale(s,s,1)` 再 `translate(4,0,0)`，返回前已 `pop`，所以 `TAIL` 处回到 GUI 缩放坐标，和 `mouseX`/`mouseY` 参数同一空间。局部坐标 `L` 实际落在屏幕 `(L+4)*s`。
- **拖拽是轮询的**：`ChatScreen` 没重写 `mouseReleased`，用 mixin 合成 override 跨版本易碎，所以渲染时每帧读 `mouseHandler.isLeftPressed()`，松开即停。

`ChatScreenScrollMixin` 在 `mouseClicked` 的 `HEAD` 起拖并吃掉事件，可选地接管 `mouseScrolled` 改步长。

构造函数里的 `new ArrayListDeque(100)` **故意没改**：`ArrayListDeque.grow()` 会按需翻倍，那是初始容量不是上限。

## 构建

需要 JDK 21。

```
./gradlew build
```

产物在 `build/libs/`。想直接试跑：

```
./gradlew runClient
```

## 状态

可用，但年轻。上限 mixin 和两个滚动 mixin 在 NeoForge 21.1.268 上加载注入均正常。滚动条几何是从 1.21.1 反编译字节码推的，如果你在特殊 `chatWidth` 或非整数 GUI 缩放下看到几像素偏移，那就是要看的地方。

## 许可

MIT。
