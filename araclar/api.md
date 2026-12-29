BUL neoforge/client/event/(Render|Submit|Viewport|sound|RegisterRender|Client|Input)
BUL extensions/.*Sound
SINIF net.neoforged.neoforge.client.extensions.common.ISoundInstanceExtension
SINIF net.minecraft.client.multiplayer.ClientLevel
SINIF net.minecraft.client.multiplayer.PlayerInfo
SINIF net.minecraft.client.multiplayer.ClientChunkCache
SINIF net.minecraft.client.renderer.LevelRenderer
SINIF net.minecraft.client.renderer.GameRenderer
SINIF net.minecraft.client.renderer.SubmitNodeCollector
SINIF net.minecraft.client.renderer.OrderedSubmitNodeCollector
SINIF net.minecraft.client.renderer.rendertype.RenderTypes
SINIF net.minecraft.client.renderer.rendertype.RenderType
SINIF net.minecraft.client.renderer.rendertype.RenderSetup
SINIF net.minecraft.client.renderer.RenderPipelines
SINIF net.minecraft.client.gui.GuiGraphicsExtractor
SINIF net.minecraft.client.Minecraft
SINIF net.minecraft.client.Options
SINIF net.minecraft.client.gui.Gui
SINIF net.minecraft.world.level.chunk.LevelChunkSection
SINIF net.minecraft.world.level.chunk.LevelChunk
SINIF net.minecraft.world.level.chunk.PalettedContainer
SINIF net.minecraft.server.level.ServerPlayer
SINIF net.neoforged.neoforge.client.event.RenderGuiLayerEvent
SINIF net.neoforged.neoforge.client.event.RenderGuiLayerEvent$Pre
SINIF net.neoforged.neoforge.client.gui.VanillaGuiLayers
SINIF net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent
SINIF net.neoforged.neoforge.client.event.RenderNameTagEvent$CanRender
SINIF net.neoforged.neoforge.event.entity.living.LivingDamageEvent$Post
SINIF net.neoforged.neoforge.client.event.ClientTickEvent$Pre
SINIF net.neoforged.neoforge.client.event.InputEvent$Key
SINIF net.minecraft.client.renderer.state.level.LevelRenderState
SINIF net.minecraft.client.renderer.state.level.CameraRenderState
SINIF net.minecraft.client.renderer.PlayerSkinRenderCache
SINIF net.minecraft.client.resources.PlayerSkin
SINIF net.minecraft.world.entity.player.PlayerSkin
SINIF net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent
SINIF net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent
SINIF net.minecraft.client.gui.screens.Screen
SINIF net.minecraft.client.gui.components.AbstractSliderButton
SINIF net.minecraft.client.gui.components.EditBox
SINIF net.minecraft.client.gui.components.Checkbox
SINIF net.minecraft.client.KeyMapping
SINIF net.minecraft.client.input.MouseButtonEvent
SINIF net.minecraft.client.gui.Hud
SINIF net.minecraft.world.level.lighting.LevelLightEngine
SINIF net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket
KOD net.minecraft.client.sounds.SoundEngine void play|PlayResult play
KOD net.minecraft.client.Camera void (setup|update|alignWithEntity)
KOD net.minecraft.client.Minecraft void (setCameraEntity|handleKeybinds)
KOD net.minecraft.client.renderer.entity.EntityRenderDispatcher (submit|extractEntity)
KOD net.minecraft.client.model.player.PlayerModel void setupAnim
KOD net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer void (submit|renderArmorPiece)
KOD net.minecraft.client.player.AbstractClientPlayer (getSkin|getPlayerInfo)
KOD net.minecraft.server.level.ServerPlayer void setCamera
KOD net.minecraft.server.network.PlayerChunkSender void (markChunkPendingToSend|sendNextChunks|dropChunk)
