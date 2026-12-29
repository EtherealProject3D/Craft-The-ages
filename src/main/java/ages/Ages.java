package ages;

import java.util.*;
import java.util.function.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;

public final class Ages implements ModInitializer {
    public interface GameAnimal {String species();}
    public interface SessionClock {
        boolean crafttheages$setHeld(boolean held);
    }
    public static void updateClock(net.minecraft.server.level.ServerLevel level){
        var clock=level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        var manager=level.clockManager();
        var instance=manager.getInstance(clock);
        int speed=clockSpeed.applyAsInt(level);
        boolean changed=instance instanceof SessionClock session&&session.crafttheages$setHeld(speed==0);
        // The saved clock codec requires a strictly positive rate, even during a pause.
        float rate=CONFIG.rate(level.getOverworldClockTime())*Math.max(1,speed);
        // Also send the effective clock state on pause/resume at an unchanged rate.
        if(changed||instance.rate()!=rate)manager.setRate(clock,rate);
    }
    static final Map<String,Item> ITEMS = new LinkedHashMap<>();
    static boolean dedicatedTabs;
    public static java.util.function.ToIntFunction<net.minecraft.server.level.ServerLevel> clockSpeed=w->1;
    public static volatile Settings CONFIG = Settings.load();
    public static java.util.function.ToIntFunction<net.minecraft.server.level.ServerLevel> monsterRate=w->CONFIG.hostilePercent();
    static final ToolMaterial EARLY = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL,60,3,1,4,ItemTags.STONE_TOOL_MATERIALS);
    static final ToolMaterial COBBLE = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL,100,4,1,5,ItemTags.STONE_TOOL_MATERIALS);
    public static Block pit, pile, tent;

    static Identifier id(String name) { return Identifier.fromNamespaceAndPath("crafttheages",name); }
    public static Item item(String name) { return Objects.requireNonNull(ITEMS.get(name),name); }
    static void add(String name, UnaryOperator<Item.Properties> setup) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,id(name));
        Item result = new Item(setup.apply(new Item.Properties().setId(key)));
        ITEMS.put(name, Registry.register(BuiltInRegistries.ITEM,key,result));
    }
    static Block block(String name, Function<BlockBehaviour.Properties,Block> create) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK,id(name));
        return Registry.register(BuiltInRegistries.BLOCK,key,create.apply(BlockBehaviour.Properties.of()
            .strength(.35f).noOcclusion().pushReaction(PushReaction.IMMOVEABLE).setId(key)));
    }
    static void tools(String prefix,ToolMaterial m) {
        add(prefix+"hatchet", p->p.axe(m,6,-3.2f));
        add(prefix+"shovel", p->p.shovel(m,1.5f,-3));
        add(prefix+"pickaxe", p->p.pickaxe(m,1,-2.8f));
        add(prefix+"hoe", p->p.hoe(m,-1,-2));
        add(prefix+"club", p->p.sword(m,2,-3));
    }

    public void onInitialize() {
        for (String name : List.of("loose_stone","wool_blanket","cow_hide","pig_hide","hide_tent"))
            add(name, p->p.stacksTo(name.equals("hide_tent")?1:64));
        for (String animal : Processing.MEAT.keySet()) {
            add(animal+"_carcass", p->p.stacksTo(16));
            add("damaged_"+animal+"_carcass", p->p.stacksTo(16));
        }
        tools("stone_",EARLY);
        tools("cobblestone_",COBBLE);
        add("flint_knife",p->p.durability(32));
        add("fire_starter",p->p.durability(32));
        add("flint_spear",p->p.spear(EARLY,.75f,.82f,.7f,4.5f,13,9,5.1f,13.75f,4.6f));
        pit = block("charcoal_pit",p->new Charcoal(p.noLootTable(),true));
        pile = block("charcoal_pile",p->new Charcoal(p,false));
        tent = block("tent",p->new Tent(p.noLootTable().sound(SoundType.WOOL)));
        net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(
            ResourceKey.create(Registries.CREATIVE_MODE_TAB,Identifier.withDefaultNamespace("tools_and_utilities")))
            .register(output->{
                if(dedicatedTabs)return;
                ITEMS.forEach((name,item)->{
                    // Keep the old IDs for existing saves only.
                    if(!name.startsWith("stone_")||name.equals("stone_club"))output.accept(new ItemStack(item));
                });
            });
        Metals.register();
        Processing.register();
        Journal.register();
        UseBlockCallback.EVENT.register(Camping::use);
        // Double plants report AIR in Block.playerDestroy. Use the original break state here.
        PlayerBlockBreakEvents.AFTER.register((level,player,pos,state,be)->{
            if(!player.preventsBlockDrops()&&player.getMainHandItem().isEmpty()&&state.is(Blocks.TALL_GRASS))
                Block.popResource(level,pos,new ItemStack(Items.TALL_GRASS));
        });
        PlayerBlockBreakEvents.BEFORE.register((level,player,pos,state,be)->
            player.isCreative() || Camping.mayHarvest(state,player.getMainHandItem()));
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var level=server.overworld();
            if (server.getTickCount()%10==0)
                server.getPlayerList().getPlayers().forEach(Journal::observe);
            updateClock(level);
        });
    }
}
