package br.autoencantar;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.pathing.PathManagers;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class AutoEncantar extends Module {
    private enum Step { CHECK, OPEN_TABLE, PUT_ITEMS, ENCHANT, TAKE_SWORD, OPEN_STONE, PUT_SWORD, TAKE_CLEAN, RING }

    private final SettingGroup sg = settings.getDefaultGroup();

    private final Setting<Integer> delay = sg.add(new IntSetting.Builder()
        .name("delay")
        .description("Ticks entre cada acao. Aumente se o servidor tiver lag.")
        .defaultValue(6).min(2).sliderMax(20).build());

    private final Setting<Integer> range = sg.add(new IntSetting.Builder()
        .name("raio")
        .description("Distancia para procurar a mesa e o rebolo.")
        .defaultValue(16).min(3).sliderMax(32).build());

    private Step step;
    private BlockPos table, stone;
    private int home, wait, age, rings, cycles;

    public AutoEncantar() {
        super(AutoEncantarAddon.CATEGORY, "auto-encantar", "Encanta a espada, usa o rebolo e repete ate acabar o XP.");
    }

    @Override
    public void onActivate() {
        if (mc.player == null || mc.level == null) {
            toggle();
            return;
        }

        table = find(Blocks.ENCHANTING_TABLE);
        stone = find(Blocks.GRINDSTONE);
        home = -1;
        // So escolhe espada SEM encantamento, para nunca apagar uma espada boa
        for (int i = 0; i < 36; i++) {
            ItemStack s = mc.player.getInventory().getItem(i);
            if (s.is(ItemTags.SWORDS) && !s.isEnchanted()) {
                home = i;
                break;
            }
        }

        wait = 0;
        rings = 0;
        cycles = 0;
        go(Step.CHECK);

        if (table == null) stop("Nao achei mesa de encantamentos por perto.");
        else if (stone == null) stop("Nao achei rebolo por perto.");
        else if (home == -1) stop("Coloque no inventario uma espada sem encantamento.");
    }

    @Override
    public void onDeactivate() {
        PathManagers.get().stop();
        if (mc.player != null) mc.player.closeContainer();
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;

        age++;
        if (wait > 0) {
            wait--;
            return;
        }
        if (age > 600) {
            stop("Travei na etapa " + step + ". Desligando.");
            return;
        }

        switch (step) {
            case CHECK -> {
                if (mc.player.experienceLevel < 1) finish("Acabou o XP!");
                else if (lapisSlot() == -1) finish("Acabou o lapis-lazuli!");
                else if (!mc.player.getInventory().getItem(home).is(ItemTags.SWORDS)) stop("A espada saiu do lugar.");
                else if (mc.player.getInventory().getItem(home).isEnchanted()) go(Step.OPEN_STONE);
                else go(Step.OPEN_TABLE);
            }
            case OPEN_TABLE -> {
                if (mc.player.containerMenu instanceof EnchantmentMenu) go(Step.PUT_ITEMS);
                else open(table);
            }
            case PUT_ITEMS -> {
                if (!(mc.player.containerMenu instanceof EnchantmentMenu menu)) {
                    go(Step.OPEN_TABLE);
                    return;
                }
                int lapis = lapisSlot();
                click(menu.containerId, menuSlot(home, 2), ContainerInput.QUICK_MOVE);
                if (menu.getGoldCount() == 0 && lapis != -1) click(menu.containerId, menuSlot(lapis, 2), ContainerInput.QUICK_MOVE);
                go(Step.ENCHANT);
                wait = delay.get();
            }
            case ENCHANT -> {
                if (!(mc.player.containerMenu instanceof EnchantmentMenu menu)) {
                    go(Step.CHECK);
                    return;
                }
                int needed = menu.costs[0];
                if (needed <= 0) return; // servidor ainda nao mandou as opcoes
                if (mc.player.experienceLevel < needed) {
                    finish("XP insuficiente: a primeira opcao pede nivel " + needed + ".");
                    return;
                }
                mc.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                go(Step.TAKE_SWORD);
                wait = delay.get();
            }
            case TAKE_SWORD -> {
                if (!(mc.player.containerMenu instanceof EnchantmentMenu menu)) {
                    go(Step.CHECK);
                    return;
                }
                if (!menu.getSlot(0).getItem().isEnchanted()) return;
                click(menu.containerId, 0, ContainerInput.PICKUP);
                click(menu.containerId, menuSlot(home, 2), ContainerInput.PICKUP);
                mc.player.closeContainer();
                go(Step.OPEN_STONE);
                wait = delay.get();
            }
            case OPEN_STONE -> {
                if (mc.player.containerMenu instanceof GrindstoneMenu) go(Step.PUT_SWORD);
                else open(stone);
            }
            case PUT_SWORD -> {
                if (!(mc.player.containerMenu instanceof GrindstoneMenu menu)) {
                    go(Step.OPEN_STONE);
                    return;
                }
                click(menu.containerId, menuSlot(home, 3), ContainerInput.QUICK_MOVE);
                go(Step.TAKE_CLEAN);
                wait = delay.get();
            }
            case TAKE_CLEAN -> {
                if (!(mc.player.containerMenu instanceof GrindstoneMenu menu)) {
                    go(Step.CHECK);
                    return;
                }
                if (menu.getSlot(2).getItem().isEmpty()) return;
                click(menu.containerId, 2, ContainerInput.PICKUP);
                click(menu.containerId, menuSlot(home, 3), ContainerInput.PICKUP);
                mc.player.closeContainer();
                info("Ciclo %d feito.", ++cycles);
                go(Step.CHECK);
                wait = delay.get() + 20; // tempo para pegar o XP devolvido
            }
            case RING -> {
                age = 0;
                mc.player.playSound(SoundEvents.BELL_BLOCK, 3f, 1f);
                wait = 20;
                if (++rings >= 5) toggle();
            }
        }
    }

    private void go(Step next) {
        step = next;
        age = 0;
    }

    private void finish(String reason) {
        PathManagers.get().stop();
        mc.player.closeContainer();
        info(reason);
        go(Step.RING);
    }

    private void stop(String reason) {
        error(reason);
        if (isActive()) toggle();
    }

    /** Anda com o Baritone ate o bloco e clica nele. */
    private void open(BlockPos pos) {
        if (!mc.player.isWithinBlockInteractionRange(pos, 0)) {
            if (!PathManagers.get().isPathing()) PathManagers.get().moveTo(pos);
            wait = 10;
            return;
        }
        PathManagers.get().stop();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        wait = delay.get();
    }

    private BlockPos find(Block block) {
        BlockPos me = mc.player.blockPosition();
        int r = range.get();
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(me.offset(-r, -4, -r), me.offset(r, 4, r))) {
            if (mc.level.getBlockState(p).getBlock() == block && (best == null || p.distSqr(me) < best.distSqr(me))) {
                best = p.immutable();
            }
        }
        return best;
    }

    private int lapisSlot() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getItem(i).getItem() == Items.LAPIS_LAZULI) return i;
        }
        return -1;
    }

    /** Converte o slot do inventario (0-35) para o slot da tela aberta. */
    private int menuSlot(int inv, int blockSlots) {
        return inv < 9 ? blockSlots + 27 + inv : blockSlots + inv - 9;
    }

    private void click(int containerId, int slot, ContainerInput type) {
        mc.gameMode.handleContainerInput(containerId, slot, 0, type, mc.player);
    }
}
