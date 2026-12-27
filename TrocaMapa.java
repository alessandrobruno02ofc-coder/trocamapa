package trocamapa;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class TrocaMapa implements ClientModInitializer {
    // e1..e9 = mapas do dropper esquerdo, d1..d9 = mapas do direito
    private static final Properties CONFIG = new Properties();
    private static final Map<Integer, Integer> TROCAS = new HashMap<>();
    private static final Set<Integer> VISTOS = new HashSet<>();
    private static final Random SORTE = new Random();
    private static int referencia = 0;
    private static MapId alvo = null;
    private static Object mundo = null;

    private static Path arquivo() {
        return FabricLoader.getInstance().getConfigDir().resolve("trocamapa.properties");
    }

    @Override
    public void onInitializeClient() {
        try (InputStream in = Files.newInputStream(arquivo())) {
            CONFIG.load(in);
        } catch (IOException semArquivo) {
            // primeira vez: ainda nao ha mapas cadastrados
        }

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            var raiz = ClientCommandManager.literal("trocamapa");
            for (String lado : new String[]{"esquerda", "direita"}) {
                raiz.then(ClientCommandManager.literal(lado).then(
                        ClientCommandManager.argument("numero", IntegerArgumentType.integer(1, 9)).executes(ctx -> {
                            var item = ctx.getSource().getPlayer().getMainHandItem();
                            MapId id = item.get(DataComponents.MAP_ID);
                            if (id == null) {
                                ctx.getSource().sendError(Component.literal("Segure um mapa preenchido."));
                                return 0;
                            }
                            int numero = IntegerArgumentType.getInteger(ctx, "numero");
                            CONFIG.setProperty(lado.substring(0, 1) + numero, String.valueOf(id.id()));
                            try (OutputStream out = Files.newOutputStream(arquivo())) {
                                CONFIG.store(out, "trocamapa");
                            } catch (IOException erro) {
                                ctx.getSource().sendError(Component.literal("Nao consegui salvar."));
                            }
                            ctx.getSource().sendFeedback(Component.literal(
                                    "Mapa #" + id.id() + " = " + numero + " (" + lado + ")"));
                            return 1;
                        })));
            }
            dispatcher.register(raiz);
        });

        ClientTickEvents.END_CLIENT_TICK.register(TrocaMapa::tick);
    }

    private static void tick(Minecraft client) {
        if (client.level != mundo) {
            mundo = client.level;
            TROCAS.clear();
            VISTOS.clear();
            referencia = 0;
        }
        if (client.level == null) return;
        // o esquerdo (ferro) sempre antes do direito (ouro)
        verificar(client, Blocks.IRON_BLOCK, "e");
        verificar(client, Blocks.GOLD_BLOCK, "d");
    }

    private static void verificar(Minecraft client, Block base, String lado) {
        for (Entity entidade : client.level.entitiesForRendering()) {
            if (!(entidade instanceof ItemEntity item) || item.tickCount > 5) continue;
            MapId mapa = item.getItem().get(DataComponents.MAP_ID);
            if (mapa == null || VISTOS.contains(item.getId())) continue;
            if (!saiuDe(client, item.blockPosition(), base)) continue;
            VISTOS.add(item.getId());

            int numero = numeroDe(lado, mapa.id());
            if (numero == 0) continue;
            if (lado.equals("e")) {
                referencia = numero;
                avisar(client, "Esquerda soltou o " + numero);
                continue;
            }
            TROCAS.remove(mapa.id());
            if (referencia > 0) { // TESTE: 100% (o normal e 75%)
                int sorteado = referencia + SORTE.nextInt(10 - referencia); // referencia..9
                String destino = CONFIG.getProperty("d" + sorteado);
                if (destino != null) TROCAS.put(mapa.id(), Integer.parseInt(destino));
                avisar(client, "Direita soltou o " + numero + ", sorteado " + sorteado
                        + (destino == null ? " (falta cadastrar esse)" : ""));
            } else {
                avisar(client, "Direita soltou o " + numero + ", mas nao vi o da esquerda");
            }
            referencia = 0;
        }
    }

    private static void avisar(Minecraft client, String texto) {
        if (client.player != null) client.player.displayClientMessage(Component.literal("[trocamapa] " + texto), false);
    }

    private static boolean saiuDe(Minecraft client, BlockPos pos, Block base) {
        for (Direction lado : Direction.Plane.HORIZONTAL) {
            BlockPos dropper = pos.relative(lado.getOpposite());
            BlockState estado = client.level.getBlockState(dropper);
            if (estado.is(Blocks.DROPPER) && estado.getValue(DispenserBlock.FACING) == lado
                    && client.level.getBlockState(dropper.below()).is(base)) {
                return true;
            }
        }
        return false;
    }

    private static int numeroDe(String lado, int id) {
        for (int n = 1; n <= 9; n++) {
            if (String.valueOf(id).equals(CONFIG.getProperty(lado + n))) return n;
        }
        return 0;
    }

    public static MapId trocarId(MapId original) {
        alvo = null;
        Integer destino = TROCAS.get(original.id());
        Minecraft client = Minecraft.getInstance();
        if (destino == null || client.level == null) return original;
        MapId novo = new MapId(destino);
        if (client.level.getMapData(novo) == null) return original; // desenho ainda nao carregado
        alvo = novo;
        return novo;
    }

    public static MapItemSavedData trocarDados(MapItemSavedData original) {
        Minecraft client = Minecraft.getInstance();
        return alvo == null || client.level == null ? original : client.level.getMapData(alvo);
    }
}
