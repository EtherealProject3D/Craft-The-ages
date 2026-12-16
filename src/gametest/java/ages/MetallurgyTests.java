package ages;

import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

public class MetallurgyTests {
    static ServerPlayer player(GameTestHelper h){return (ServerPlayer)h.makeMockServerPlayer(GameType.SURVIVAL);}
    static ItemStack stack(String id){return new ItemStack(Metals.lookup(id));}
    @GameTest public void progression(GameTestHelper h){
        var tiers=List.of("stone","copper","bronze","iron","mild_steel","tool_steel","diamond");
        var blocks=List.of(Blocks.COPPER_ORE,Metals.BLOCKS.get("tin_ore"),Blocks.IRON_ORE,
            Metals.BLOCKS.get("nickel_ore"),Blocks.DIAMOND_ORE,Blocks.OBSIDIAN,Blocks.ANCIENT_DEBRIS);
        int[] durability={60,120,180,250,650,1000,1561};
        float[] speed={3,4.5f,5,6,7,8,8};
        for(int i=0;i<tiers.size();i++){
            var tool=i==0?new ItemStack(Items.STONE_PICKAXE):stack(tiers.get(i)+"_pickaxe");
            h.assertTrue(tool.getMaxDamage()==durability[i],"durability "+i);
            h.assertTrue(tool.get(DataComponents.TOOL).getMiningSpeed(Blocks.STONE.defaultBlockState())==speed[i],"speed "+i);
            for(int j=0;j<blocks.size();j++){
                var s=blocks.get(j).defaultBlockState();
                h.assertTrue(Camping.mayHarvest(s,tool)==(i>=j),"gate "+i+" against "+j);
                if(i>=j)h.assertTrue(tool.isCorrectToolForDrops(s),"drop "+i+" against "+j);
            }
        }
        h.succeed();
    }
    @GameTest public void metallurgy(GameTestHelper h){
        var p=player(h);
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var world=h.getLevel();
        world.setBlockAndUpdate(pos,Metals.BLOCKS.get("unfired_clay_furnace").defaultBlockState());
        Kiln k=(Kiln)world.getBlockEntity(pos);
        p.addItem(new ItemStack(Items.CHARCOAL,3));
        h.assertTrue(k.start(p,Kiln.RECIPES.getFirst(),1),"cure");
        for(int i=0;i<30;i++)k.advance(world);
        h.assertTrue(world.getBlockState(pos).is(Metals.BLOCKS.get("clay_furnace")),"clay");
        world.setBlockAndUpdate(pos,Metals.BLOCKS.get("brick_furnace").defaultBlockState());
        k=(Kiln)world.getBlockEntity(pos);
        p.addItem(new ItemStack(Items.COPPER_INGOT,3));
        p.addItem(stack("tin_ingot"));
        h.assertTrue(k.start(p,Kiln.RECIPES.get(5),1),"bronze");
        for(int i=0;i<15;i++)k.advance(world);
        h.assertTrue(k.ready.is(Ages.item("bronze_ingot"))&&k.ready.getCount()==4,"bronze output");
        k.collect(p);
        p.addItem(new ItemStack(Items.RAW_IRON));
        h.assertTrue(!k.start(p,Kiln.RECIPES.get(6),1),"iron needs coal");
        p.addItem(new ItemStack(Items.COAL,3));
        h.assertTrue(k.start(p,Kiln.RECIPES.get(6),1),"iron");
        for(int i=0;i<15;i++) k.advance(world);
        k.collect(p);
        p.addItem(new ItemStack(Ages.item("coal_dust"),2));
        h.assertTrue(k.start(p,Kiln.RECIPES.get(7),1),"steel");
        for(int i=0;i<15;i++) k.advance(world);
        k.collect(p);
        p.addItem(stack("nickel_ingot"));
        h.assertTrue(!k.start(p,Kiln.RECIPES.get(8),1),"need reinforced");
        world.setBlockAndUpdate(pos,Metals.BLOCKS.get("reinforced_furnace").defaultBlockState());
        k=(Kiln)world.getBlockEntity(pos);
        h.assertTrue(k.start(p,Kiln.RECIPES.get(8),1),"tool steel");
        for(int i=0;i<15;i++) k.advance(world);
        h.assertTrue(k.ready.is(Ages.item("tool_steel_ingot")),"refined");
        h.succeed();
    }

    @GameTest public void forgeAndRepair(GameTestHelper h){
        var p=player(h);
        var inv=p.getInventory();
        for(var tier:Metals.TIERS)for(int i=0;i<Metals.SHAPES.size();i++){
            inv.clearContent();
            var part=Metals.lookup(Metals.component(tier,i));
            var cost=Metals.COST[i];
            Workshop.forge(p,tier,i);
            h.assertTrue(Workshop.available(p,part)==0,"no free component");
            inv.setItem(0,new ItemStack(Metals.metal(tier),cost));
            Workshop.forge(p,tier,i);
            h.assertTrue(Workshop.available(p,part)==1&&Workshop.available(p,Metals.metal(tier))==0,"paid "+tier+" "+i);
            if(i<7){
                var items=new ArrayList<ItemStack>();
                items.add(new ItemStack(part));items.add(new ItemStack(Items.STICK));
                if(i!=4&&i!=6)items.add(new ItemStack(Items.STICK));
                var output=SurvivalTests.craft(h,CraftingInput.of(1,items.size(),items));
                h.assertTrue(output.is(Metals.lookup(tier+"_"+Metals.SHAPES.get(i))),"assemble "+tier+" "+i);
            }
        }
        var tool=stack("mild_steel_pickaxe");
        tool.setDamageValue(640);
        inv.setItem(0,tool);
        inv.setItem(1,stack("mild_steel_ingot"));
        Workshop.repair(p,true);
        h.assertTrue(tool.getDamageValue()==640,"copper anvil insufficient");
        Workshop.repair(p,false);
        h.assertTrue(tool.getDamageValue()==315&&inv.getItem(1).isEmpty(),"restored half");
        var fine=stack("tool_steel_pickaxe");
        fine.setDamageValue(700);
        inv.setItem(0,fine);
        inv.setItem(1,stack("tool_steel_ingot"));
        Workshop.repair(p,false);
        h.assertTrue(fine.getDamageValue()==700,"tool steel repair blocked");
        h.succeed();
    }
    @GameTest public void lastKnifeUse(GameTestHelper h){
        var enchantment=h.getLevel().registryAccess().get(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING).orElseThrow();
        var recipe=new Processing();
        for(String animal:Processing.MEAT.keySet())for(boolean damaged:new boolean[]{false,true}){
            var carcass=stack((damaged?"damaged_":"")+animal+"_carcass");
            var extra=switch(animal){
                case "rabbit" -> Items.RABBIT_HIDE;
                case "chicken" -> Items.FEATHER;
                case "sheep" -> Ages.item("wool_blanket");
                case "deer","bear" -> Ages.item("wild_hide");
                case "boar" -> Ages.item("pig_hide");
                default -> Ages.item(animal+"_hide");
            };
            int count=animal.equals("rabbit")?(damaged?0:1):(damaged?1:2);
            for(int blade:new int[]{0,2}){
                var knife=stack("tool_steel_knife");
                knife.setDamageValue(knife.getMaxDamage()-1);
                knife.enchant(enchantment,1);
                var grid=SurvivalTests.grid(3,blade==0?knife:carcass,ItemStack.EMPTY,blade==0?carcass:knife);
                var output=SurvivalTests.craft(h,grid);
                var rest=recipe.getRemainingItems(grid);
                h.assertTrue(output.is(Processing.MEAT.get(animal)),"meat "+animal);
                h.assertTrue(rest.get(blade).is(Ages.item("tool_steel_scrap"))&&rest.get(blade).getCount()==1,"knife scrap");
                h.assertTrue(rest.get(1).is(Ages.item("bound_tool_steel_knife"))&&
                    rest.get(1).get(DataComponents.STORED_ENCHANTMENTS).getLevel(enchantment)==1,"bound knife book");
                var drop=rest.get(2-blade);
                h.assertTrue(drop.getCount()==count&&(count==0||drop.is(extra)),"secondary drop "+animal);
            }
        }
        h.succeed();
    }
    @GameTest public void inheritance(GameTestHelper h){
        var w=h.getLevel();
        var tool=stack("tool_steel_pickaxe");
        var efficiency=w.registryAccess().get(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY).orElseThrow();
        var mending=w.registryAccess().get(net.minecraft.world.item.enchantment.Enchantments.MENDING).orElseThrow();
        tool.enchant(efficiency,5);
        var book=Binding.book(tool);
        var fresh=stack("tool_steel_pickaxe");
        h.assertTrue(Binding.combine(fresh,book,14).stack().isEmpty(),"shelf gate");
        h.assertTrue(Binding.combine(stack("tool_steel_axe"),book,15).stack().isEmpty(),"wrong type");
        h.assertTrue(Binding.combine(stack("diamond_pickaxe"),book,15).stack().isEmpty(),"wrong tier");
        var plan=Binding.combine(fresh,book,15);
        h.assertTrue(plan.cost()==1&&plan.stack().getEnchantments().getLevel(efficiency)==5,"restore V");
        var normal=new ItemStack(Items.ENCHANTED_BOOK);
        var stored=new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        stored.upgrade(mending,1);
        normal.set(DataComponents.STORED_ENCHANTMENTS,stored.toImmutable());
        h.assertTrue(Binding.combine(fresh,normal,15).stack().isEmpty(),"no mending");
        h.assertTrue(Binding.combine(stack("mild_steel_pickaxe"),normal,0).stack().isEnchanted(),"mending on mild");
        var p=player(h);
        var pos=new BlockPos(2,2,2);
        var abs=h.absolutePos(pos);
        p.setPos(abs.getX()+.5,abs.getY(),abs.getZ()+.5);
        tool.setDamageValue(999);
        tool.hurtAndBreak(1,w,p,ignored->{});
        h.assertTrue(tool.isEmpty(),"tool broken");
        h.assertItemEntityCountIs(Ages.item("tool_steel_scrap"),pos,2,3);
        h.assertItemEntityCountIs(Ages.item("bound_tool_steel_pickaxe"),pos,2,1);
        h.succeed();
    }
    @GameTest public void interruptedBatch(GameTestHelper h){
        var w=h.getLevel();
        var pos=new BlockPos(2,2,2);
        var abs=h.absolutePos(pos);
        h.setBlock(pos,Metals.BLOCKS.get("reinforced_furnace"));
        var k=(Kiln)w.getBlockEntity(abs);
        var p=player(h);
        p.addItem(new ItemStack(Items.COAL));
        p.addItem(new ItemStack(Ages.item("tool_steel_scrap"),3));
        h.assertTrue(k.start(p,Kiln.RECIPES.get(9),4),"start scrap batch");
        k.advance(w);
        var restored=(Kiln)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(abs,w.getBlockState(abs),
            k.saveWithFullMetadata(w.registryAccess()),w.registryAccess());
        h.assertTrue(restored!=null&&restored.remaining==29&&restored.pending.getCount()==3&&restored.recycling,"persistent batch");
        w.destroyBlock(abs,true);
        h.assertItemEntityCountIs(Ages.item("tool_steel_scrap"),pos,2,3);
        h.assertItemEntityNotPresent(Ages.item("mild_steel_ingot"),pos,2);
        h.succeed();
    }
    @GameTest public void materialChecks(GameTestHelper h){
        var mortar=stack("mortar_and_pestle");
        h.assertTrue(SurvivalTests.craft(h,SurvivalTests.grid(2,mortar,new ItemStack(Items.CHARCOAL))).isEmpty(),"mineral only");
        h.assertTrue(SurvivalTests.craft(h,SurvivalTests.grid(2,mortar,new ItemStack(Items.COAL))).getCount()==4,"dust yield");
        var a=stack("tool_steel_axe");
        a.setDamageValue(999);
        var remains=new Processing().getRemainingItems(SurvivalTests.grid(2,a,new ItemStack(Items.OAK_LOG)));
        h.assertTrue(remains.get(0).is(Ages.item("tool_steel_scrap"))&&remains.get(0).getCount()==3,"crafting break");
        h.assertTrue(SurvivalTests.craft(h,SurvivalTests.grid(2,a,a.copy())).isEmpty(),"no field repairs");
        h.succeed();
    }

    static ItemStack fire(GameTestHelper h,Block block,Item input,Item fuel){
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        w.removeBlock(pos,false);
        w.setBlockAndUpdate(pos,block.defaultBlockState());
        var furnace=(net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity)w.getBlockEntity(pos);
        furnace.setItem(0,new ItemStack(input));
        furnace.setItem(1,new ItemStack(fuel));
        for(int i=0;i<240;i++)net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(w,pos,w.getBlockState(pos),furnace);
        return furnace.getItem(2);
    }
    @GameTest public void heat(GameTestHelper h){
        h.assertTrue(fire(h,Blocks.FURNACE,Items.RAW_IRON,Items.COAL).isEmpty(),"no stone furnace iron");
        h.assertTrue(fire(h,Blocks.FURNACE,Items.BEEF,Items.CHARCOAL).is(Items.COOKED_BEEF),"food");
        h.assertTrue(fire(h,Blocks.BLAST_FURNACE,Items.RAW_IRON,Items.CHARCOAL).isEmpty(),"blast needs coal");
        h.assertTrue(fire(h,Blocks.BLAST_FURNACE,Items.RAW_GOLD,Items.COAL).isEmpty(),"blast iron only");
        h.assertTrue(fire(h,Blocks.BLAST_FURNACE,Items.RAW_IRON,Items.COAL).is(Items.IRON_INGOT),"blast works");
        h.succeed();
    }
    @GameTest public void books(GameTestHelper h){
        var p=player(h);
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        level.setBlockAndUpdate(pos,Blocks.ENCHANTING_TABLE.defaultBlockState());
        int count=0;
        var efficiency=level.registryAccess().get(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY).orElseThrow();
        var stored=new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        stored.upgrade(efficiency,2);
        var book=new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS,stored.toImmutable());
        h.assertTrue(Binding.combine(book,book,6).stack().get(DataComponents.STORED_ENCHANTMENTS).getLevel(efficiency)==3,"book merging");
        var inv=p.getInventory();
        inv.setItem(0,stack("tool_steel_pickaxe"));
        inv.setItem(1,book);
        inv.setItem(2,new ItemStack(Items.LAPIS_LAZULI,2));
        p.experienceLevel=3;
        Binding.apply(p,pos);
        h.assertTrue(p.experienceLevel==3&&!inv.getItem(1).isEmpty(),"shelves missing");
        for(var offset:EnchantingTableBlock.BOOKSHELF_OFFSETS){
            level.setBlockAndUpdate(pos.offset(offset),Blocks.BOOKSHELF.defaultBlockState());
            if(++count==15)break;
        }
        h.assertTrue(Binding.shelves(level,pos)==15,"shelf count");
        Binding.apply(p,pos);
        h.assertTrue(p.experienceLevel==1&&inv.getItem(1).isEmpty()&&inv.getItem(2).isEmpty(),"binding costs");
        var heirloom=Binding.book(inv.getItem(0));
        var grind=new net.minecraft.world.inventory.GrindstoneMenu(1,inv);
        h.assertTrue(grind.getSlot(0).mayPlace(heirloom),"bound book accepted");
        grind.getSlot(0).set(heirloom);
        h.assertTrue(grind.getSlot(2).getItem().is(Items.BOOK),"release enchantments");
        h.succeed();
    }
    @GameTest public void bronzeDrops(GameTestHelper h){
        var p=player(h);
        var pos=new BlockPos(3,2,3);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack("bronze_pickaxe"));
        h.setBlock(pos,Blocks.STONE);
        p.gameMode.destroyBlock(h.absolutePos(pos));
        h.assertItemEntityPresent(Ages.item("loose_stone"),pos,2);
        h.assertItemEntityNotPresent(Items.COBBLESTONE,pos,2);
        h.setBlock(pos,Metals.BLOCKS.get("tin_ore"));
        p.gameMode.destroyBlock(h.absolutePos(pos));
        h.assertItemEntityPresent(Ages.item("raw_tin"),pos,2);
        h.succeed();
    }
    @GameTest public void smithing(GameTestHelper h){
        var p=player(h);
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        w.setBlockAndUpdate(pos,Blocks.ANVIL.defaultBlockState());
        var menu=new Workshop.NameMenu(2,p.getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.create(w,pos),Blocks.ANVIL);
        var tool=stack("tool_steel_helmet");
        tool.setDamageValue(55);
        menu.getSlot(0).set(tool.copy());
        menu.setItemName("Crown");
        h.assertTrue(menu.getSlot(2).getItem().getHoverName().getString().equals("Crown"),"rename");
        menu.getSlot(1).set(tool.copy());
        h.assertTrue(menu.getSlot(2).getItem().isEmpty(),"no anvil bypass");
        h.succeed();
    }

    @GameTest public void oreGeneration(GameTestHelper h){
        var registry=h.getLevel().registryAccess();
        var biome=registry.get(net.minecraft.world.level.biome.Biomes.PLAINS).orElseThrow().value();
        for(var name:List.of("tin_ore","nickel_ore")){
            var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE,Ages.id(name));
            var feature=registry.get(key).orElseThrow();
            h.assertTrue(biome.getGenerationSettings().features().stream().anyMatch(set->set.contains(feature)),name+" in plains");
        }
        h.succeed();
    }
}
