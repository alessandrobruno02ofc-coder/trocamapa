package trocamapa.mixin;

import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import trocamapa.TrocaMapa;

@Mixin(MapRenderer.class)
public class MapRendererMixin {
    @ModifyVariable(method = "extractRenderState", at = @At("HEAD"), argsOnly = true)
    private MapId trocamapa$id(MapId id) {
        return TrocaMapa.trocarId(id);
    }

    @ModifyVariable(method = "extractRenderState", at = @At("HEAD"), argsOnly = true)
    private MapItemSavedData trocamapa$dados(MapItemSavedData dados) {
        return TrocaMapa.trocarDados(dados);
    }
}
