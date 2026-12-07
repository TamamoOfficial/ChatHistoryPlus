# Chat History Plus

A client-side NeoForge mod for **Minecraft 1.21.1** that raises the vanilla chat history caps and makes
the chat scrollbar actually usable.

## The problem

Vanilla `ChatComponent` keeps three independent buffers, each capped at 100:

| Buffer | Field | Cap site | Holds |
|---|---|---|---|
| Raw messages | `allMessages` | `addMessageToQueue` | one entry per chat message |
| Display lines | `trimmedMessages` | `addMessageToDisplayQueue` | one entry per **wrapped line** |
| Input history | `recentChat` | `addRecentChat` | entries behind the Up arrow |

The middle one is the tighter limit and the one players actually hit: it counts wrapped lines, not
messages, so a single multi-line system message can consume three or four slots. Your real scrollback
is frequently 20-30 messages, not 100.

On top of that the scrollbar is decorative. `ChatScreen.mouseClicked` offers each click to
`handleChatQueueClicked` (the "release a delayed message" strip) and then to the input box; nothing ever
maps a click on the bar to a scroll position. With a long backlog the wheel is the only way to move.

## What this mod does

**Raises the caps.** All three buffers become configurable, defaulting to 2000 messages / 4000 lines /
500 input entries. The trimming loops themselves are left alone — only the threshold constant moves.

**Makes the bar draggable.** The 2px vanilla bar is replaced with a 6px one you can grab and drag, with
3px of pick slack on each side. The thumb highlights while held.

**Configurable wheel speed.** Vanilla hardcodes `delta * 7`. Fine for 100 lines, painful for 4000.
Shift+wheel keeps vanilla's one-line-at-a-time behaviour.

**Optional: keep history across disconnects.** `Gui.onDisconnected` calls `clearMessages(true)`, which
wipes both the scrollback and the input history. Off by default because it changes vanilla behaviour.

## Configuration

`config/chathistoryplus-client.properties`, created on first launch. Restart after editing.

```properties
# Raw messages kept (100 - 20000)
maxMessages=2000

# Wrapped display lines kept (100 - 40000). This is the effective scrollback limit.
maxLines=4000

# Up-arrow input history (100 - 2000)
maxInputHistory=500

# Replace the decorative bar with a draggable one
draggableScrollbar=true

# Lines per wheel notch. 7 is vanilla exactly; raising it makes long backlogs navigable.
scrollSpeed=7

# Keep scrollback and input history after disconnecting
keepHistoryOnDisconnect=false
```

Values are clamped, so a typo cannot turn the chat buffer into an out-of-memory problem.

## Installation

Client-side only. Drop the jar in `mods` next to NeoForge 21.1.x on Minecraft 1.21.1. It does not need
to be installed on the server, and it works on servers you do not control — with the caveat that the
client can only show messages the server actually sent it. Anything from before you joined does not
exist on the client and cannot be recovered by a client-side mod.

## How it works

Three mixins, no MixinExtras dependency beyond what NeoForge already ships.

`ChatComponentCapMixin` uses `@ModifyConstant` on the three methods above. Each contains exactly one
`bipush 100`, so the match is unambiguous:

```java
@ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100), require = 1)
private int chathistoryplus$maxMessages(int original)
{
    return ChatHistoryConfig.maxMessages();
}
```

`ChatComponentScrollMixin` injects at `TAIL` of `render` and draws its own bar *over* the vanilla one
rather than reimplementing ~900 bytes of drawing code that changes between versions. Drawing and hit
testing share one geometry helper so they cannot drift apart.

Two details worth knowing if you maintain this:

- **Coordinate space.** `render` pushes a pose, applies `scale(s, s, 1)` then `translate(4, 0, 0)`, and
  pops it before returning. So at `TAIL` we are back in GUI-scaled screen coordinates, the same space as
  the `mouseX`/`mouseY` arguments. A local coordinate `L` reached the screen at `(L + 4) * s` on x.
- **The drag is polled, not event-driven.** `ChatScreen` does not override `mouseReleased`, and
  synthesising an override through a mixin is fragile across versions, so the render pass simply reads
  `mouseHandler.isLeftPressed()` each frame and stops when the button is released.

`ChatScreenScrollMixin` intercepts `mouseClicked` at `HEAD` to start a drag and consume the event, and
optionally `mouseScrolled` to apply the configured step size.

The constructor's `new ArrayListDeque(100)` is deliberately *not* patched: `ArrayListDeque.grow()` doubles
the backing array on demand, so it is an initial capacity, not a cap.

## Building

Requires JDK 21.

```
./gradlew build
```

The jar lands in `build/libs/`. To try it without installing:

```
./gradlew runClient
```

## Status

Working, but young. The cap mixin and both scroll mixins load and inject cleanly on NeoForge 21.1.268.
The scrollbar geometry is derived from decompiled 1.21.1 bytecode; if you see it offset by a few pixels on
an unusual `chatWidth` or a non-integer GUI scale, that is where to look.

## Licence

MIT.
