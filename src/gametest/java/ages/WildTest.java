package ages;

import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import static ages.TradeTest.*;
import static net.minecraft.world.level.gamerules.GameRules.*;

final class WildTest {
    private static String kind(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();}
    private static List<Mob> guards(ServerLevel w,BlockPos at){
        return w.getEntitiesOfClass(Mob.class,new AABB(at).inflate(24),e->kind(e).equals("bandit"));
    }
    private static Mob animal(ServerLevel w,String species,BlockPos at){
        var type=BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("crafttheages:"+species));
        var m=(Mob)type.create(w,EntitySpawnReason.COMMAND);
        if(species.equals("deer"))m.setUUID(new UUID(0x721000001L,at.asLong()&~1L));
        m.snapTo(at,22,0);
        m.setYBodyRot(22);
        m.setYHeadRot(22);
        m.setNoAi(true);
        check(w.addFreshEntity(m),"spawn "+species);
        return m;
    }
    private static void food(ServerLevel w){
        var recipes=w.getServer().getRecipeManager();
        for(String species:List.of("deer","boar","bear"))for(boolean damaged:List.of(true,false)){
            var cut=new ItemStack(Ages.item((damaged?"damaged_":"")+species+"_carcass"));
            var grid=CraftingInput.of(3,1,List.of(new ItemStack(Ages.item("flint_knife")),ItemStack.EMPTY,cut));
            var out=Processing.process(grid);
            check(out!=null&&out.result().getCount()==(damaged?1:2)&&out.extra().getCount()==out.result().getCount()
                &&out.result().is(species.equals("boar")?Items.PORKCHOP:Ages.item("raw_game"))
                &&out.extra().is(Ages.item(species.equals("boar")?"pig_hide":"wild_hide")),"cuts "+species);
        }
        var input=new SingleRecipeInput(new ItemStack(Ages.item("raw_game")));
        check(recipes.getRecipeFor(RecipeType.CAMPFIRE_COOKING,input,w).orElseThrow().value().assemble(input).is(Ages.item("roast_game")),"campfire");
        check(recipes.getRecipeFor(RecipeType.SMELTING,input,w).isPresent()&&recipes.getRecipeFor(RecipeType.SMOKING,input,w).isPresent(),"cook");
        var d=new ItemStack(Items.DIAMOND);
        var steel=new ItemStack(Ages.item("tool_steel_ingot"));
        var pattern=CraftingInput.of(3,3,List.of(d,steel,d,d,new ItemStack(Items.NETHERRACK),d,d,d,d));
        check(recipes.getRecipeFor(RecipeType.CRAFTING,pattern,w).orElseThrow().value().assemble(pattern).is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),"template");
        var h=new ItemStack(Ages.item("wild_hide"));
        var i=new ItemStack(Items.STICK);
        var tent=CraftingInput.of(3,3,List.of(h,i,h,h,i,h,i,h,i));
        check(recipes.getRecipeFor(RecipeType.CRAFTING,tent,w).orElseThrow().value().assemble(tent).is(Ages.item("hide_tent")),"tent");
    }
    private static void sell(ServerPlayer p,String role,String name){
        var item=Ages.item(name);
        p.getInventory().setItem(7,new ItemStack(item));
        shop(p,role);
        click(p,6,0);
        int before=balance(p);
        for(int i=10;i<36;i++)if(icon(p,i).is(item)){
            click(p,i,0);
            click(p,31,0);
            check(count(p,item)==0&&balance(p)>before,"sale "+name);
            return;
        }
        throw new AssertionError("Missing shop offer "+name);
    }
    private static List<Mob> wild(ServerLevel w,BlockPos camp){
        return w.getEntitiesOfClass(Mob.class,new AABB(camp).inflate(100),
            e->!e.isNoAi()&&e instanceof Ages.GameAnimal);
    }
    // Advance only the local population checks, without moving the town clock.
    private static void population(ServerLevel w,BlockPos camp){
        try{
            var method=Class.forName("ages.town.Wildlife").getDeclaredMethod("repopulate",ServerLevel.class,ServerPlayer.class);
            method.setAccessible(true);
            for(int pass=0;pass<2;pass++){
                wild(w,camp).forEach(Entity::discard);
                for(int i=0;i<20&&wild(w,camp).isEmpty();i++)method.invoke(null,w,w.players().getFirst());
                var animals=wild(w,camp);
                check(!animals.isEmpty()&&animals.size()<=4,"population return "+pass);
                for(var mob:animals)check(mob.distanceToSqr(w.players().getFirst())>26*26,"herd too near");
                System.out.println("WILD recovery "+pass+" count "+animals.size());
            }
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    static void run(ClientGameTestContext c,TestServerContext server){
        BlockPos[] fire=new BlockPos[1];
        server.runCommand("difficulty normal");
        server.runOnServer(s->{
            var w=s.overworld();
            System.out.println("WILD spawn rules "+w.getGameRules().get(SPAWN_MOBS)+" "+w.getGameRules().get(SPAWN_MONSTERS));
            w.getGameRules().set(SPAWN_MOBS,true,s);
            w.getGameRules().set(SPAWN_MONSTERS,true,s);
            food(w);
            var stop=ResourceKey.create(Registries.STRUCTURE,Identifier.parse("crafttheages:wayside"));
            var route=w.findNearestMapStructure(HolderSet.direct(w.registryAccess().get(stop).orElseThrow()),new BlockPos(0,80,0),128,false);
            check(route!=null,"wayside");
            var column=route.offset(6,0,12);
            boolean lantern=false;
            for(int y=64;y<215&&!lantern;y++)lantern=w.getBlockState(new BlockPos(column.getX(),y,column.getZ())).is(Blocks.LANTERN);
            check(lantern,"wayside lamp "+route);
            System.out.println("BETA wayside generated at "+route);
            var key=ResourceKey.create(Registries.STRUCTURE,Identifier.parse("crafttheages:outlaw_camp"));
            var found=w.findNearestMapStructure(HolderSet.direct(w.registryAccess().get(key).orElseThrow()),new BlockPos(0,80,0),80,false);
            check(found!=null,"outlaw camp");
            System.out.println("WILD located "+found);
            fire[0]=found.offset(8,0,8);
        });
        var a=fire[0];
        server.runCommand("tp @a "+a.getX()+" 115 "+a.getZ());
        c.waitTicks(180);
        server.runOnServer(s->{
            var w=s.overworld();
            var start=w.structureManager().getStructureWithPieceAt(a,h->h.unwrapKey().orElseThrow().identifier().getPath().equals("outlaw_camp"));
            if(!start.isValid()){
                for(int y=63;y<210;y++)if(w.getBlockState(new BlockPos(a.getX(),y,a.getZ()+2)).is(Blocks.CAMPFIRE)){
                    fire[0]=new BlockPos(a.getX(),y,a.getZ());break;
                }
            }else{
                var box=start.getBoundingBox();
                fire[0]=new BlockPos(box.minX()+5,box.minY()+3,box.minZ()+5);
            }
            System.out.println("WILD camp "+fire[0]+" guards "+guards(w,fire[0]).size());
            check(w.getBlockState(fire[0].offset(0,0,2)).is(Blocks.CAMPFIRE),"campfire");
            check(guards(w,fire[0]).size()==2,"two guards");
        });
        var camp=fire[0];
        server.runCommand("tp @a "+(camp.getX()+0.5)+" "+(camp.getY()+0.8)+" "+(camp.getZ()+5.25)+" 180 8");
        shot(c,"wild_camp");
        server.runCommand("gamemode survival @a");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            p.getInventory().clearContent();
            p.teleportTo(camp.getX()+0.5,camp.getY(),camp.getZ()+3.5);
        });
        c.waitTicks(30);
        server.runOnServer(s->check(guards(s.overworld(),camp).stream().noneMatch(m->m.getTarget()!=null),"warning"));
        c.waitTicks(80);
        server.runOnServer(s->{
            var w=s.overworld();
            var p=w.players().getFirst();
            var pair=guards(w,camp);
            check(pair.stream().anyMatch(m->m.getTarget()==p),"pursuit");
            for(var guard:pair){
                p.teleportTo(guard.getX(),guard.getY(),guard.getZ());
                guard.interact(p,InteractionHand.MAIN_HAND,guard.position());
            }
            check(guards(w,camp).size()==1,"only one capture");
            p.teleportTo(camp.getX()+20,camp.getY()+10,camp.getZ());
        });
        server.runCommand("gamemode creative @a");
        c.waitTicks(30);
        Mob[] herd=new Mob[3];
        server.runOnServer(s->{
            var w=s.overworld();
            check(guards(w,camp).stream().noneMatch(m->m.getTarget()!=null),"retreat");
            for(int x=-5;x<=5;x++)for(int z=3;z<=9;z++){
                var site=camp.offset(x,0,z);
                w.setBlock(site.below(),Blocks.GRASS_BLOCK.defaultBlockState(),2);
                for(int y=0;y<=5;y++)w.setBlock(site.above(y),Blocks.AIR.defaultBlockState(),2);
            }
            herd[0]=animal(w,"deer",camp.offset(3,0,4));
            herd[1]=animal(w,"boar",camp.offset(0,0,4));
            herd[2]=animal(w,"bear",camp.offset(-3,0,4));
        });
        server.runCommand("tp @a "+(camp.getX()+0.5)+" "+(camp.getY()+0.6)+" "+(camp.getZ()+9.75)+" 180 13");
        shot(c,"wild_herd");
        c.waitTicks(50);
        c.runOnClient(mc->{
            var pages=new ArrayList<net.minecraft.network.chat.Component>();
            for(var extra:JournalClient.supplements)extra.accept(mc.player,pages);
            check(pages.stream().filter(n->n.getString().startsWith("Field notes")).count()==3,"animal notes "+pages);
            check(pages.stream().anyMatch(n->n.getString().startsWith("Camp capture")),"journal capture");
        });
        server.runOnServer(s->{
            population(s.overworld(),camp);
            herd[2].setNoAi(false);
        });
        c.waitTicks(15);
        server.runOnServer(s->{
            var w=s.overworld();
            check(herd[2].getTarget()==herd[0]||herd[2].getTarget()==herd[1],"foraging");
            var mate=animal(w,"deer",camp.offset(3,0,6));
            var player=w.players().getFirst();
            player.getInventory().setItem(0,new ItemStack(Items.WHEAT,4));
            for(var parent:List.of(herd[0],mate))parent.interact(player,InteractionHand.MAIN_HAND,parent.position());
            check(w.getEntitiesOfClass(Mob.class,new AABB(camp).inflate(12),b->kind(b).equals("deer")&&b.isBaby()).size()==1,"breeding");
            System.out.println("BETA deer breeding and upgrade template OK");
            herd[0].hurtServer(w,w.damageSources().generic(),100);
            check(!w.getEntitiesOfClass(ItemEntity.class,new AABB(camp).inflate(10),
                e->e.getItem().is(Ages.item("damaged_deer_carcass"))).isEmpty(),"carcass drop");
        });
        server.runCommand("gamemode spectator @a");
        server.runCommand("tp @a -6856 93 72");
        c.waitTicks(280);
        server.runCommand("tp @a -6859 68 73");
        server.runCommand("gamemode survival @a");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            board(p);
            click(p,20,0);
            check(icon(p,14).is(Items.LEAD),"report capture");
            int before=balance(p);
            click(p,14,0);
            click(p,14,0);
            check(balance(p)==before+12&&icon(p,14).is(Items.CAMPFIRE),"single payout");
            click(p,12,0);
            check(icon(p,13).isEmpty(),"daily limit");
            sell(p,"Butcher","raw_game");
            sell(p,"Tanner","wild_hide");
            System.out.println("WILD passed camp, pursuit, capture, hunting, recipes and town reward");
        });
    }
}
