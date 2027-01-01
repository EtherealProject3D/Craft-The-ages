package ages;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** The same list of parts drives the Creative tabs, flat showroom and generated architecture. */
public final class Decor {
    private record Entry(Block block,int tab){}
    private static final Map<String,Entry> CATALOG=new LinkedHashMap<>();
    private static final Map<Block,String> IDS=new IdentityHashMap<>();
    private static final List<String> TABS=List.of("timber","signs","tavern","homes","shops","streets",
        "forestry","agriculture","kitchen","metallurgy","tools","armory","commerce","transport","primitive");
    private static final List<String> ICONS=List.of("braced_panel","striped_awning","copper_tankard","key_rack",
        "merchant_scales","wall_lantern","flint_hatchet","barley","smoked_meat","mild_steel_ingot",
        "tool_steel_pickaxe","tool_steel_chestplate","gold_coin","wagon_kit","fire_starter");
    public static List<String> ids(){return List.copyOf(CATALOG.keySet()).subList(0,72);}
    public static List<String> all(){return List.copyOf(CATALOG.keySet());}
    public static Set<Block> signboards(){
        var signs=new LinkedHashSet<Block>();
        for(var entry:CATALOG.values())if(entry.block instanceof SignPiece)signs.add(entry.block);
        return Set.copyOf(signs);
    }
    public static String id(BlockState state){return IDS.getOrDefault(state.getBlock(),"");}
    public static boolean backCabinet(BlockState state){
        return switch(id(state)){
            case "back_bar_cabinet","back_bar_corner","back_plate_counter","back_plate_corner"->true;
            default->false;
        };
    }
    private static boolean backRun(BlockState state,Direction toward){
        String id=id(state);
        return (id.equals("bar_basin")||id.equals("back_bar_cabinet")||id.equals("back_plate_counter")||id.equals("kitchen_prep_counter")||state.getBlock() instanceof BarCounter&&id.startsWith("back_"))
            &&state.getValue(Piece.FACING)==toward;
    }
    /** For a north-facing corner, the north run opens west and the west run opens north. */
    public static boolean joinsBackBar(BlockGetter w,BlockPos pos,Direction front){
        var side=front.getCounterClockWise();
        return backRun(w.getBlockState(pos.relative(front)),side)&&backRun(w.getBlockState(pos.relative(side)),front);
    }
    public static BlockState state(String id,Direction front){
        Entry p=CATALOG.get(id);
        if(p==null)return null;
        return p.block.defaultBlockState().setValue(Piece.FACING,front==null||front.getAxis().isVertical()?Direction.NORTH:front);
    }
    static class Piece extends HorizontalDirectionalBlock {
        final boolean tall,wall;
        final Map<Direction,VoxelShape> shapes;
        Piece(Properties properties,String[] data){
            super(properties);
            String id=data[0];
            wall=data[2].equals("wall");
            double[] b=new double[6];
            for(int i=0;i<6;i++)b[i]=Double.parseDouble(data[3+i]);
            tall=b[4]>17&&!id.equals("kitchen_prep_counter");
            var shape=switch(id){
                case "stone_arch"->Shapes.or(box(0,0,3,3,16,13),box(13,0,3,16,16,13),box(3,13,3,13,16,13));
                case "window_surround"->Shapes.or(box(0,0,0,16,2,16),box(1,2,3,4,13,13),box(12,2,3,15,13,13),box(0,13,2,16,16,14));
                case "street_lamp"->Shapes.or(box(3,0,6,13,6,16),box(6,6,9,10,30,13),box(5,18,1,11,30,7));
                case "waypost"->Shapes.or(box(5,0,6,11,32,12),box(0,10,5,16,27,7));
                case "guild_waypost"->Shapes.or(box(6,0,7,10,16,11),box(0,5,5,16,15,8));
                case "oak_post"->Shapes.or(box(2,0,2,14,3,14),box(4,3,4,12,16,12));
                case "armchair"->Shapes.or(box(1,0,1,15,8,15),box(1,8,11,15,17,15),box(1,8,1,4,11,11),box(12,8,1,15,11,11));
                case "street_bench"->Shapes.or(box(0,0,3,16,8,12),box(0,8,11,16,15,14));
                case "kitchen_prep_counter"->box(0,0,0,16,16,16);
                case "sales_counter"->box(0,0,1,16,16,16);
                case "bar_corner","corner_counter"->Shapes.or(box(0,0,1,16,16,16),box(1,0,0,16,16,1));
                case "knee_brace","oak_bracket"->Shapes.or(box(5,0,12,11,16,16),box(5,12,0,11,16,12),box(5,6,6,11,12,12));
                default->box(b[0],b[1],b[2],b[3],b[4],b[5]);
            };
            shapes=Shapes.rotateHorizontal(shape);
            registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
        @Override protected void affectNeighborsAfterRemoval(BlockState state,net.minecraft.server.level.ServerLevel level,BlockPos pos,boolean moved){
            super.affectNeighborsAfterRemoval(state,level,pos,moved);
            if(Decor.id(state).equals("guest_ledger"))ages.town.GuestLedger.removed(level,pos);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
            if(tall&&!ctx.getLevel().isEmptyBlock(ctx.getClickedPos().above()))return null;
            if(id(defaultBlockState()).equals("back_bar_corner")||id(defaultBlockState()).equals("back_plate_corner")){
                for(var front:Direction.Plane.HORIZONTAL)
                    if(joinsBackBar(ctx.getLevel(),ctx.getClickedPos(),front))return defaultBlockState().setValue(FACING,front);
            }
            Direction face=ctx.getClickedFace();
            return defaultBlockState().setValue(FACING,wall&&face.getAxis().isHorizontal()?face:ctx.getHorizontalDirection().getOpposite());
        }
        @Override protected VoxelShape getShape(BlockState state,BlockGetter w,BlockPos pos,CollisionContext context){
            return shapes.get(state.getValue(FACING));
        }
    }
    private static final class SignPiece extends Piece implements EntityBlock {
        SignPiece(Properties properties,String[] data){super(properties,data);}
        @Override public ages.town.Signboard newBlockEntity(BlockPos pos,BlockState state){
            return new ages.town.Signboard(pos,state);
        }
    }
    private static void part(String[] data){
        String id=data[0];
        int light=switch(id){
            case "hearth","iron_chandelier","street_lamp"->15;
            case "wall_lantern"->14;
            case "reading_lamp"->12;
            case "guild_plaque","guild_brass","guild_parchment","guild_waypost"->0;
            default->id.startsWith("guild_")?10:0;
        };
        boolean stone=Set.of("water_cistern","lime_plaster","fieldstone","stone_plinth","window_surround","stone_arch","stone_trough","village_well","hearth","stone_hearth_oven","stone_oven_hood","drain_grate").contains(id);
        boolean fabric=id.endsWith("_awning")||id.endsWith("_banner")||id.equals("blue_runner")||id.equals("awning_corner");
        boolean metal=Set.of("milk_churn","merchant_scales","copper_tankard","copper_pan_rack","wall_lantern","iron_chandelier").contains(id);
        var block=Ages.block(id,p->{
            // BedBlock handles both halves, occupancy, respawn and dimension rules.
            if(id.equals("oak_bed"))return new BedBlock(DyeColor.BLUE,p.mapColor(MapColor.COLOR_BLUE)
                .sound(SoundType.WOOD).strength(.2f).bounceRestitution(.75f).fallDistanceReduction(.5f)
                .ignitedByLava().pushReaction(PushReaction.POPPED));
            p.strength(stone?1.6f:fabric?.5f:1.0f)
                .mapColor(stone?MapColor.STONE:fabric?MapColor.WOOL:metal?MapColor.METAL:MapColor.WOOD)
                .sound(id.equals("lemonade_dispenser")?SoundType.GLASS:stone?SoundType.STONE:fabric?SoundType.WOOL:metal?SoundType.METAL:SoundType.WOOD);
            if(light>0)p.lightLevel(s->light);
            if(data[2].equals("wall")||data[2].equals("ornament")||id.equals("guild_waypost"))p.noCollision();
            if(id.startsWith("guild_"))return new SignPiece(p,data);
            if(id.equals("luggage_chest"))return new LuggageChest(p,data);
            if(id.equals("serving_tray"))return new ServingTray(p,data);
            return switch(id){
                case "bar_counter","back_bar_counter"->new BarCounter(p,data,Vessel.TANKARD);
                case "glass_counter","back_glass_counter"->new BarCounter(p,data,Vessel.GLASS);
                case "goblet_counter","back_goblet_counter"->new BarCounter(p,data,Vessel.GOBLET);
                case "kitchen_serving_counter","back_plate_counter","back_plate_corner","plate_counter"->new KitchenBlocks.Counter(p,data);
                case "stone_hearth_oven"->new KitchenBlocks.Oven(p,data);
                case "copper_pan_rack"->new KitchenBlocks.Rack(p,data);
                case "kitchen_prep_counter"->new KitchenBlocks.Prep(p,data);
                default->new Piece(p,data);
            };
        });
        CATALOG.put(id,new Entry(block,Integer.parseInt(data[1])));
        IDS.put(block,id);
        var key=ResourceKey.create(Registries.ITEM,Ages.id(id));
        var properties=new Item.Properties().setId(key).useBlockDescriptionPrefix();
        if(block instanceof BedBlock)properties.stacksTo(1);
        Ages.ITEMS.put(id,Registry.register(BuiltInRegistries.ITEM,key,new BlockItem(block,properties)));
    }
    private static int category(String id){
        if(id.startsWith("music_disc_")||id.startsWith("empty_")||id.startsWith("plated_"))return 2;
        if(id.equals("copper_pan")||Beverages.ALCOHOL.contains(id)||Beverages.glass(id))return 8;
        var part=CATALOG.get(id);
        if(part!=null)return part.tab;
        if(id.startsWith("stone_")&&!id.equals("stone_club")||id.equals("cobblestone_hatchet"))return -1;
        if(id.endsWith("_sapling")||id.endsWith("_round_log")||id.equals("flint_hatchet")||id.equals("cut_branch")||id.equals("chopping_block"))return 6;
        if(FarmGoods.CROPS.contains(id)||id.endsWith("_seeds")||id.endsWith("_trough")||id.endsWith("watering_can"))return 7;
        if(id.endsWith("_coin"))return 12;
        if(id.equals("wagon_kit"))return 13;
        if(id.matches(".*_(club|spear|sword|helmet|chestplate|leggings|boots)"))return 11;
        if(id.matches(".*_(knife|pickaxe|axe|shovel|hoe)"))return 10;
        if(id.endsWith("_carcass")||id.endsWith("_hide"))return 14;
        return switch(id){
            case "manure","compost","nesting_box","linen"->7;
            case "flour","raw_game","roast_game","hand_mill","butter_churn","cheese_press","drying_rack","smokehouse","brewing_barrel",
                "fruit_press","cooking_pot","bread_oven","cheese","butter","porridge","vegetable_stew",
                "jerky","smoked_meat","dried_fish"->8;
            case "wool_blanket","loose_stone","field_guide","fire_starter","hide_tent"->14;
            default->9;
        };
    }
    public static void register(){
        Ages.add("copper_pan",p->p.stacksTo(1));
        try(var input=Objects.requireNonNull(Decor.class.getResourceAsStream("/ages-decor.tsv"));
            var reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
            reader.lines().forEach(line->part(line.split("\t")));
        }catch(IOException e){throw new UncheckedIOException(e);}
        Ages.dedicatedTabs=true;
        var bins=new ArrayList<List<Item>>();
        for(int i=0;i<TABS.size();i++)bins.add(new ArrayList<>());
        for(Item item:BuiltInRegistries.ITEM){
            var name=BuiltInRegistries.ITEM.getKey(item);
            if(!name.getNamespace().equals("crafttheages"))continue;
            int page=category(name.getPath());
            if(page>=0)bins.get(page).add(item);
        }
        for(int i=0;i<TABS.size();i++){
            String path=TABS.get(i);
            Item icon=Objects.requireNonNull(BuiltInRegistries.ITEM.getValue(Ages.id(ICONS.get(i))));
            var items=List.copyOf(bins.get(i));
            Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,Ages.id("catalog/"+path),FabricCreativeModeTab.builder()
                .title(Component.translatable("tab.crafttheages."+path)).icon(()->new ItemStack(icon))
                .displayItems((ctx,out)->items.forEach(item->out.accept(new ItemStack(item)))).build());
        }
    }
    private Decor(){}
}
