# Mixin map

Target: Minecraft **1.21.11** with official Mojang mappings. Every target below was checked
against the Loom-decompiled 1.21.11 sources (`genSourcesWithVineflower`), not guessed.

Rule: mixins only fire events or expose accessors. Logic lives in modules and services.

| Mixin | Target | Injection point | Why |
|---|---|---|---|
| `KeyboardHandlerMixin` | `KeyboardHandler.keyPress(long, int, KeyEvent)` | `HEAD`, cancellable | Posts `wrock.event.events.KeyEvent` before vanilla or the open screen sees the key; drives keybinds; lets listeners swallow keys. The 1.21.9+ signature takes a `net.minecraft.client.input.KeyEvent` record, not loose ints. |
| `MouseHandlerMixin` | `MouseHandler.onButton(long, MouseButtonInfo, int)` | `HEAD`, cancellable | Posts `MouseEvent`, so modules can see or consume clicks first. |
| `MinecraftMixin` | `Minecraft.setLevel(ClientLevel)` | `HEAD` | New world or dimension: clears the gate's "leaving" flag and posts `WorldChangeEvent(level)`. |
| `MinecraftMixin` | `Minecraft.disconnect(Screen, boolean, boolean)` | `HEAD` | Every disconnect path delegates here. Disables cheats *before* the integrated-server shutdown loop keeps ticking the client; posts `WorldChangeEvent(null)`. |
| `LocalPlayerAccessor` | `LocalPlayer.canStartSprinting()` | `@Invoker` | Sprint reuses vanilla's exact sprint rules. |
| `LocalPlayerMixin` | `LocalPlayer.sendPosition()` | `HEAD` + `TAIL` | `PlayerUpdateEvent.Pre/Post`. The RotationManager swaps the server rotation in at HEAD and restores the camera rotation at TAIL, so this is the one place the packet's yaw/pitch come from. |
| `ClientPacketListenerMixin` | `ClientPacketListener.sendChat(String)` | `HEAD`, cancellable | `ChatEvent.Send`. `.` commands are cancelled here and never sent. A rewritten message is re-sent once, with a reentrancy guard. |
| `ClientPacketListenerMixin` | `handleMovePlayer` / `handleRotatePlayer` | `TAIL` | The server set our rotation; resyncs the RotationManager. TAIL only runs on the main thread. |
| `CommandSuggestionsMixin` | `CommandSuggestions.updateCommandInfo()` | `HEAD`, cancellable | Chat-box tab completion for `.` commands from Wrock's Brigadier dispatcher. Leaves `currentParse` null on purpose: vanilla's usage-hint code would pass its own `ClientSuggestionProvider` into Wrock's command tree. |
| `ConnectionMixin` | `Connection.send(Packet, ChannelFutureListener, boolean)` | `HEAD`, cancellable | `PacketEvent.Send`. Every send overload delegates here. |
| `ConnectionMixin` | `Connection.channelRead0(ChannelHandlerContext, Packet)` | `HEAD`, cancellable | `PacketEvent.Receive` (netty thread). |
| `ConnectionInvoker` | `Connection.channelRead0` | `@Invoker` | Re-dispatches a replaced inbound packet. |
| `MultiPlayerGameModeMixin` | `MultiPlayerGameMode.attack(Player, Entity)` | `HEAD`, cancellable | `AttackEntityEvent`; feeds the Target info and Combo HUD elements. |
| `ClientPacketListenerMixin` | `handleSetTime(ClientboundSetTimePacket)` | `TAIL` | Feeds the TPS estimate from the server's ~1/s time updates, with no per-packet event allocation. |
| `MinecraftMixin` | `Minecraft.setScreen(Screen)` | `HEAD`, `@ModifyVariable` | Swaps vanilla `TitleScreen` for Wrock's menu while the MainMenu module is on. The "Vanilla menu" button bypasses it once. |

**Packet hooks are client-side only.** In singleplayer the integrated server's connections are
the same `Connection` class. Only connections whose `receiving` flow is `CLIENTBOUND` post
events, so server-side traffic never fires client events on the server thread. They also skip
building the event entirely when nothing listens (`EventBus.hasListeners`).

Ticks, the HUD and lifecycle don't need mixins: they come from Fabric API
(`ClientTickEvents.START/END_CLIENT_TICK`, `ClientPlayConnectionEvents.JOIN`,
`ClientLifecycleEvents.CLIENT_STOPPING`, `HudElementRegistry.addLast`).

## Stage 4: rendering

| Mixin | Target | Injection point | Why |
|---|---|---|---|
| `LevelRendererMixin` | `LevelRenderer.renderLevel(GraphicsResourceAllocator, DeltaTracker, boolean, Camera, Matrix4f, Matrix4f, Matrix4f, GpuBufferSlice, Vector4f, boolean)` | `HEAD` | Captures the view rotation, projection (with bobbing) and culling projection, the camera position and the partial tick, for `Projection` (2D labels, frustum culls). Read-only. |
| `ChunkSectionsToRenderMixin` | `ChunkSectionsToRender.renderGroup(ChunkSectionLayerGroup, GpuSampler)` | `RETURN`, group `TRIPWIRE` | Draws every 3D overlay (`Render3DEvent`) inside the main pass, after terrain, entities and translucent blocks. See "Why not a Fabric world-render event" below. |
| `GameRendererMixin` | `close()` | `RETURN` | Frees `Render3D`'s vertex buffers. |
| `GameRendererMixin` | `getFov(Camera, float, boolean)` | `RETURN`, cancellable | Zoom divides the final FOV. |
| `GameRendererMixin` | `bobHurt(PoseStack, float)` | `HEAD`, cancellable | NoRender "Hurt camera". |
| `GameRendererMixin` | `displayItemActivation(ItemStack)` | `HEAD`, cancellable | NoRender "Totem animation". |
| `GameRendererMixin` | `renderItemInHand(float, boolean, Matrix4f)` | `HEAD`, cancellable | No first-person hand while Freecam has detached the camera. |
| `GameRendererMixin` | `getNightVisionScale(LivingEntity, float)` (static) | `HEAD`, cancellable | Fullbright: full night-vision scale. |
| `LightTextureMixin` | `LightTexture.updateLightTexture(float)`: first `LocalPlayer.hasEffect(Holder)` call | `@ModifyExpressionValue`, ordinal 0 | Fullbright: the lightmap takes its night-vision branch without a real effect (no fake potion icon, nothing sent). Owner checked in bytecode. |
| `LevelChunkMixin` | `LevelChunk.setBlockState(BlockPos, BlockState, int)` | `RETURN` | `BlockUpdateEvent` for client-level chunks only (the integrated server's chunks are skipped); scanners re-queue the chunk. |
| `ScreenEffectRendererMixin` | `renderFire`, `renderWater`, `renderTex` (all static) | `HEAD`, cancellable | NoRender fire, water and in-wall overlays. |
| `EntityGlowMixin` | `Entity.getTeamColor()` | `HEAD`, cancellable | ESP "Glow" mode colors the vanilla outline per entity (client-level entities only). |
| `MinecraftMixin` | `Minecraft.shouldEntityAppearGlowing(Entity)` | `HEAD`, cancellable | ESP "Glow" mode turns the vanilla outline on. |
| `SectionCompilerMixin` | `SectionCompiler.compile`: `BlockState.getRenderShape()` | `@WrapOperation` | Xray: non-ore blocks compile as `INVISIBLE`. |
| `SectionCompilerMixin` | `SectionCompiler.compile`: `FluidState.isEmpty()` | `@ModifyExpressionValue` | Xray: fluids hidden too. |
| `SectionCompilerMixin` | `SectionCompiler.compile`: `BlockState.isSolidRender()` | `@ModifyExpressionValue` | Xray: nothing occludes, so ore faces next to hidden stone are emitted. |
| `ModelBlockRendererMixin` | `ModelBlockRenderer.shouldRenderFace(...)` (static) | `HEAD`, cancellable | Xray: every face of a kept block renders. |
| `LivingEntityRendererMixin` | `getRenderType(LivingEntityRenderState, boolean, boolean, boolean)` | `RETURN`, cancellable | Chams: swaps in Wrock's no-depth-test entity pipeline. |
| `LivingEntityRendererMixin` | `shouldShowName(LivingEntity, double)` | `HEAD`, cancellable | Hides vanilla nameplates while Nametags draws its own. |
| `CameraMixin` | `Camera.setup(Level, Entity, boolean, boolean, float)` | `TAIL` | Freecam: moves the camera to the free position and marks it detached, so your own body renders. |
| `KeyboardInputMixin` | `KeyboardInput.tick()` | `TAIL` | Freecam: movement keys drive the camera; the player's input is cleared, so the player stands still. |
| `EntityTurnMixin` | `Entity.turn(double, double)` | `HEAD`, cancellable | Freecam: mouse look turns the camera, not the player. |
| `MouseHandlerMixin` | `onScroll(long, double, double)` | `HEAD`, cancellable | Zoom: scroll adjusts the zoom factor while zoomed. |
| `MouseHandlerMixin` | `turnPlayer(double)`: first `Double.doubleValue()` | `@ModifyExpressionValue`, ordinal 0 | Zoom: mouse sensitivity scales with the zoom factor. Checked in bytecode. |
| `LevelTimeWeatherMixin` | `Level.getDayTime()`, `getRainLevel(float)`, `getThunderLevel(float)` | `HEAD`, cancellable | TimeChanger / WeatherChanger, applied only when `this` is the `ClientLevel` (the server's level is untouched). |

| `MouseHandlerMixin` | `MouseHandler.handleAccumulatedMovement()` | `TAIL` | Once per frame, after the mouse turned the camera: applies that frame's share of a client-side rotation (`CameraSmoother`), so aim never steps at tick rate. |
| `LocalPlayerMixin` | `LocalPlayer.move(MoverType, Vec3)` | `HEAD`, `@ModifyVariable` on the motion | Posts `MoveEvent`; listeners may change or cancel the move. Builds a new `Vec3` only when a listener changed it. |
| `MinecraftInvoker` | `Minecraft.startAttack()`, `startUseItem()`, field `rightClickDelay` | `@Invoker` / `@Accessor` | Clicks through vanilla's own click paths instead of reimplementing them. |

**Through Fabric API (no mixin):** chunk load and unload (`ClientChunkEvents`), entity add and
remove (`ClientEntityEvents`), block-entity load and unload for StorageESP
(`ClientBlockEntityEvents`), the HUD layers, and NoRender's boss bar and scoreboard
(`HudElementRegistry.replaceElement` on `BOSS_BAR` and `SCOREBOARD`).

### Why not a Fabric world-render event

Fabric API 0.141 for 1.21.11 rebuilt world rendering around a frame graph. The available
hooks are `START_MAIN`, `BEFORE_ENTITIES`, `AFTER_ENTITIES`, `BEFORE_TRANSLUCENT`,
`BEFORE_BLOCK_OUTLINE`, `BEFORE_DEBUG_RENDER`, `END_EXTRACTION`; the spec's `LAST` no longer
exists. `BEFORE_DEBUG_RENDER` fires during extraction, *before* the frame graph's "clear"
pass, so anything drawn there is wiped. Tested in game: overlays drawn there were invisible.
Overlays therefore draw at the end of the `TRIPWIRE` section group, the last thing in the main
pass. `BEFORE_TRANSLUCENT` is a fallback: if the TRIPWIRE hook hasn't fired for two frames
(Sodium replaces chunk rendering), overlays draw from there instead.

### 2D layers

- `wrock:world_overlay`: attached after vanilla's `MISC_OVERLAYS` (vignette, pumpkin). Fires
  `WorldOverlay2DEvent` for nametags, health bars, 2D ESP boxes and waypoint labels. The
  crosshair, hotbar, chat and Wrock's HUD all draw over it.
- `wrock:hud`: the last layer. Fires `Render2DEvent`; the HUD subscribes at the lowest priority,
  so its panels are drawn last.

## Version 1.1: utility modules

| Mixin | Target | Injection point | Why |
|---|---|---|---|
| `ChatComponentMixin` | `ChatComponent.addMessage(Component, MessageSignature, GuiMessageTag)` | `HEAD`, `@ModifyVariable` on the message | BetterChat timestamps and anti-spam. The one-argument overload delegates here. |
| `ChatComponentAccessor` | `ChatComponent.allMessages`, `refreshTrimmedMessages()` | `@Accessor` / `@Invoker` | Anti-spam replaces the previous copy of a repeated line. |
| `FishingHookAccessor` | `FishingHook.biting` | `@Accessor` | AutoFish reads the synced bite flag (the one vanilla uses for the bobber dip). |
| `LevelRendererAccessor` | `LevelRenderer.destroyingBlocks` | `@Accessor` | BreakIndicators reads vanilla's break progress per breaking entity. |
| `LevelRendererMixin` | `LevelRenderer.renderBlockOutline(BufferSource, PoseStack, boolean, LevelRenderState)` | `HEAD`, cancellable | BlockSelection can hide vanilla's outline. |

AutoReconnect adds its button through Fabric API's `ScreenEvents.AFTER_INIT` (no mixin).

## Version 1.2: movement, player and performance

| Mixin | Target | Injection point | Why |
|---|---|---|---|
| `MovePlayerPacketAccessor` | `ServerboundMovePlayerPacket.onGround` | `@Mutable @Accessor` | NoFall marks falling movement packets as on-ground. The server reads fall damage only from this flag. |
| `MultiPlayerGameModeAccessor` | `MultiPlayerGameMode.destroyDelay` | `@Accessor` | FastBreak clears the 5-tick pause between blocks. |
| `LivingEntityAccessor` | `LivingEntity.noJumpDelay` | `@Accessor` | NoJumpDelay clears the 10-tick wait between jumps. |
| `PlayerMixin` | `Player.isStayingOnGroundSurface()` | `HEAD`, cancellable | SafeWalk: vanilla's sneak edge-stop without sneaking, local player only. |
| `EntityRenderDispatcherMixin` | `EntityRenderDispatcher.shouldRender(Entity, Frustum, double, double, double)` | `RETURN`, cancellable | EntityCap skips entities past the per-section cap. |
| `LevelRendererMixin` | `LevelRenderer.renderLevel(...)` | `HEAD` (existing hook) | Also resets EntityCap's per-frame counters. |

Flight and Speed use the existing `MoveEvent` (`LocalPlayer.move`); Step uses a transient
modifier on vanilla's `step_height` attribute; FastUse uses the existing `rightClickDelay`
accessor in `MinecraftInvoker`. No new events.

## Sodium / Iris

Tested with Sodium 0.8.14 and Iris 1.10.8 (shaders off and on); results are in
`docs/TESTING.md`. No mixin conflicts. Sodium replaces `SectionCompiler` and
`ModelBlockRenderer`, so Xray's hooks can't apply; Xray refuses to enable under Sodium and says
why. With a shader pack on, Iris must be told which pack program draws each custom pipeline:
`IrisCompat` does that through Iris's public API (`IrisApi.assignPipeline`, by reflection, so
Iris stays optional).
