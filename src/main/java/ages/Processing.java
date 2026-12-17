package ages;

import java.util.*;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

class Processing extends CustomRecipe {
    static final Map<String,Item> MEAT=new LinkedHashMap<>(Map.of("cow",Items.BEEF,"pig",Items.PORKCHOP,"sheep",Items.MUTTON,
        "rabbit",Items.RABBIT,"chicken",Items.CHICKEN));
    static final Map<String,Item> PLANKS=new HashMap<>();
    private static final Processing INSTANCE=new Processing();
    private static final RecipeSerializer<Processing> TYPE=new RecipeSerializer<>(MapCodec.unit(INSTANCE),StreamCodec.unit(INSTANCE));

    // Vanilla advancements still reference these recipe IDs. Keep them bound without offering a craft.
    private static final class Retired extends Processing {

        static final RecipeSerializer<Retired> DISABLED = new RecipeSerializer<>(MapCodec.unit((java.util.function.Supplier<Retired>)Retired::new),StreamCodec.of((buf,recipe)->{},buf->new Retired()));
        @Override public boolean matches(CraftingInput grid,Level level){ return false; }
        @Override public ItemStack assemble(CraftingInput grid){ return ItemStack.EMPTY; }
        @Override public RecipeSerializer<Retired> getSerializer(){ return DISABLED; }
    }
    static void register() {
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,Ages.id("retired"),Retired.DISABLED);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,Ages.id("processing"),TYPE);
        for (String wood:"oak spruce birch poplar acacia jungle dark_oak pale_oak mangrove cherry crimson warped bamboo".split(" ")) {
            boolean nether=wood.equals("crimson")||wood.equals("warped");
            String[] parts=nether?new String[]{"stem","hyphae"}:wood.equals("bamboo")?new String[]{"block"}:new String[]{"wood","log"};
            for (String part:parts) for (String prefix:List.of("","stripped_"))
                PLANKS.put(prefix+wood+"_"+part,BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(wood+"_planks")));
        }
    }
    public RecipeSerializer<? extends Processing> getSerializer(){ return TYPE; }
    record Output(ItemStack result,ItemStack extra,int tool,int input){}
    static Output process(CraftingInput grid) {
        if(grid.ingredientCount()!=2) return null;
        int tool=-1,input=-1;
        for(int i=0;i<grid.size();i++){
            ItemStack stack=grid.getItem(i);
            if(stack.isEmpty()) continue;
            if(stack.is(ItemTags.AXES)||Metals.KNIVES.contains(stack.getItem())||stack.is(Ages.item("mortar_and_pestle"))) tool=i;
            else input=i;
        }
        if(tool<0||input<0) return null;
        ItemStack material=grid.getItem(input), implement=grid.getItem(tool);
        if(implement.is(Ages.item("mortar_and_pestle")))
            return material.is(Items.COAL)?new Output(new ItemStack(Ages.item("coal_dust"),4),ItemStack.EMPTY,tool,input):null;
        if(Metals.KNIVES.contains(implement.getItem())) {
            // Opposite sides of a full bench. A 2x2 inventory cannot span three columns.
            if(grid.width()!=3 || grid.height()!=1) return null;
            for(var entry:MEAT.entrySet()){
                String name=entry.getKey();
                boolean damaged=material.is(Ages.item("damaged_"+name+"_carcass"));
                if(!damaged&&!material.is(Ages.item(name+"_carcass"))) continue;
                int count=damaged?1:2;
                ItemStack extra=switch(name){
                    case "deer","bear" -> new ItemStack(Ages.item("wild_hide"),count);
                    case "boar" -> new ItemStack(Ages.item("pig_hide"),count);
                    case "chicken" -> new ItemStack(Items.FEATHER,count);
                    case "rabbit" -> damaged?ItemStack.EMPTY:new ItemStack(Items.RABBIT_HIDE);
                    case "sheep" -> new ItemStack(Ages.item("wool_blanket"),count);
                    default -> new ItemStack(Ages.item(name+"_hide"),count);
                };
                int meat=name.equals("rabbit")||name.equals("chicken")?1:count;
                return new Output(new ItemStack(entry.getValue(),meat),extra,tool,input);
            }
            return null;
        }
        if(Camping.cutBranch!=null&&material.is(Camping.cutBranch)&&implement.is(ItemTags.AXES)
                &&(Camping.flint(implement)||!Camping.basic(implement)))
            return new Output(new ItemStack(Items.OAK_PLANKS,2),ItemStack.EMPTY,tool,input);
        var key=BuiltInRegistries.ITEM.getKey(material.getItem());
        if(!key.getNamespace().equals("minecraft")) return null;
        Item planks=PLANKS.get(key.getPath());
        if(planks==null||!Camping.canCut(implement,key.getPath())) return null;
        return new Output(new ItemStack(planks,Camping.basic(implement)?2:4),ItemStack.EMPTY,tool,input);
    }
    public boolean matches(CraftingInput grid, Level level){ return process(grid)!=null; }
    public ItemStack assemble(CraftingInput grid){
        Output out=process(grid);
        return out==null?ItemStack.EMPTY:out.result;
    }
    public NonNullList<ItemStack> getRemainingItems(CraftingInput grid){
        var result=NonNullList.withSize(grid.size(),ItemStack.EMPTY);
        Output out=process(grid);
        if(out!=null) {
            ItemStack tool=grid.getItem(out.tool).copyWithCount(1);
            if(tool.isDamageableItem()) tool.setDamageValue(tool.getDamageValue()+1);
            if(!tool.isDamageableItem()||tool.getDamageValue()<tool.getMaxDamage()) result.set(out.tool,tool);
            result.set(out.input,out.extra);
            if(tool.isBroken()&&Metals.refined(tool)){
                result.set(out.tool,Binding.scraps(tool));
                if(tool.isEnchanted()){
                    // Carcass recipes always span three slots. Reserve the empty
                    // middle for the book so the hide, blanket or feathers survive.
                    int bookSlot=Metals.KNIVES.contains(tool.getItem())?1:out.input;
                    result.set(bookSlot,Binding.book(tool));
                }
            }
        }
        return result;
    }
}
