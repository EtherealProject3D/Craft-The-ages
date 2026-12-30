package ages.town;

import java.util.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import static ages.town.Law.tell;

// Public commands are also the buttons on the town circular. Only the server
// chooses the town, resolves identities, prices the exchange and moves goods.
final class Council {
    enum Craft {
        blacksmith("coal","iron_ingot"),farmer("wheat_seeds","wheat"),butcher("beef","cooked_beef"),
        baker("wheat","bread"),innkeeper("potato","baked_potato"),merchant("sugar_cane","paper"),
        carpenter("oak_log","chest"),tanner("cow_hide","leather"),guard("coal","torch"),hunter("wild_hide","leather");
        final String input,product;
        Craft(String raw,String output){input=raw;product=output;}
        Market.Good material(){return Market.goods.get(input);}
        Market.Good output(){return Market.goods.get(product);}
    }
    static final AttachmentType<Integer> DANGER=AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
        .buildAndRegister(Identifier.parse("crafttheages:danger"));
    static final AttachmentType<Integer> HERDS=AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
        .buildAndRegister(Identifier.parse("crafttheages:herds"));
    static final AttachmentType<Boolean> SCENES=AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL)
        .buildAndRegister(Identifier.parse("crafttheages:public_sentences"));
    static boolean scenes(ServerLevel w){return w.getAttachedOrElse(SCENES,ages.Ages.CONFIG.graphicCapitalPunishment());}
    static void register(){
        ages.Ages.monsterRate=w->w.getAttachedOrElse(DANGER,ages.Ages.CONFIG.hostilePercent());
        CommandRegistrationCallback.EVENT.register((dispatcher,context,environment)->dispatcher.register(
            Commands.literal("ages").executes(ctx->run(ctx.getSource().getPlayerOrException(),"help"))
                .then(Commands.argument("choice",StringArgumentType.greedyString()).executes(ctx->
                    run(ctx.getSource().getPlayerOrException(),StringArgumentType.getString(ctx,"choice"))))));
    }
    static void links(ServerPlayer p,String... options){
        var row=Component.empty();
        for(String option:options){
            String[] args=option.split("=",2);
            row.append(Component.literal("["+args[0]+"] ").withStyle(s->s.withColor(0xffd887)
                .withClickEvent(new ClickEvent.RunCommand("/ages "+args[args.length-1]))));
        }
        p.sendSystemMessage(row);
    }
    static boolean trusted(Ledger b,String owner,String guest){
        return b.claims().containsKey("trust."+owner+"."+guest);
    }
    static int run(ServerPlayer p,String input){
        var w=p.level();
        var args=input.strip().split(" +");
        String action=args[0],arg=args.length>1?args[1]:"";
        if(w!=w.getServer().overworld()){tell(p,"Return to the Overworld first.");return 0;}
        if(action.equals("games"))return Games.run(p,args);
        if(action.equals("ledger"))return GuestLedger.run(p,args);
        if(action.equals("dine"))return Dining.command(p,args);
        if(action.equals("clock"))return DesignClock.run(p,args);
        if(action.equals("design"))return Design.visit(p,arg);
        if(action.equals("farm"))return Farm.command(p,args);
        if(action.equals("trail"))return Frontier.command(p,args);
        if(action.equals("freight"))return Haul.command(p,args);
        if(action.equals("settings")){
            tell(p,"Public sentences "+(scenes(w)?"on":"off")+" · Graphic effects require local opt-in.");
            tell(p,"Monster rate "+ages.Ages.monsterRate.applyAsInt(w)+"% · Herd limit "+w.getAttachedOrElse(HERDS,8));
            if(!Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack()))return 0;
            switch(arg){
                case "public"->w.setAttached(SCENES,true);
                case "private"->w.setAttached(SCENES,false);
                case "quiet"->w.setAttached(DANGER,0);
                case "normal"->w.removeAttached(DANGER);
                case "wild"->w.setAttached(DANGER,60);
                case "sparse"->w.setAttached(HERDS,4);
                case "default"->w.removeAttached(HERDS);
                case "abundant"->w.setAttached(HERDS,12);
                default->{
                    links(p,"Public sentences=settings public","Private sentences=settings private");
                    links(p,"Quiet=settings quiet","Configured=settings normal","Wild=settings wild");
                    links(p,"4 animals=settings sparse","8 animals=settings default","12 animals=settings abundant");
                    return 1;
                }
            }
            tell(p,"Saved for this world · "+arg);return 1;
        }
        if(action.equals("map")){Roads.atlas(p);return 1;}
        if(action.equals("terrain")){
            boolean rtf=ages.TerrainProfile.active(w.registryAccess());
            tell(p,(rtf?"ReTerraForged preset active":"No active ReTerraForged preset")
                +" · Sea level "+w.getSeaLevel()+" · Build range "+w.getMinY()+" to "+w.getMaxY());
            var town=Town.find(w,p.blockPosition());
            if(town!=null)tell(p,town.location()+" · "+town.plan.size+" · Market elevation "+town.plan.base);
            if(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack())){
                var row=Component.empty();
                for(String id:List.of("market_town","wayside","outlaw_camp"))
                    row.append(Component.literal("[Locate "+id.replace('_',' ')+"] ").withStyle(style->
                        style.withColor(0xffd887).withClickEvent(new ClickEvent.RunCommand("/locate structure crafttheages:"+id))));
                p.sendSystemMessage(row);
            }
            return 1;
        }
        if(action.equals("help")){
            tell(p,"Craft the Ages · Open chat to click. Use /ages anywhere in the Overworld.");
            links(p,"Homestead=farm","Wilderness=trail","Freight=freight");
            links(p,"map","town","guild","works","land","court","access","settings","terrain");
            return 1;
        }
        var t=Town.find(w,p.blockPosition());
        if(t==null||p.isSpectator()||!p.isAlive()){tell(p,"Visit a settlement in person.");return 0;}
        var current=Ledger.read(w,t);
        if(action.equals("court")){
            var entry=Exile.history(p).get(t.id);
            if(entry!=null)tell(p,t.name+" · "+entry.status());
            var a=Law.local(p,t);
            if(a==null){tell(p,"No charges in "+t.name+".");return 1;}
            tell(p,t.name+" · "+a.crime().title+" · "+a.crime().sentence());
            if(a.crime()==Warrant.Crime.DAMAGE||a.crime()==Warrant.Crime.TRESPASS)tell(p,current.claims().getOrDefault("evidence."+p.getStringUUID(),"Reported to the watch"));
            if(a.held())return 1;
            links(p,"Accept sentence=surrender");
            if(a.crime().nights==1)links(p,"Settle for 24 nickel=fine");
            return 1;
        }
        if(Law.held(p)||p.containerMenu!=p.inventoryMenu||!p.inventoryMenu.getCarried().isEmpty()){
            tell(p,"Finish your current business first.");return 0;
        }
        if(action.equals("surrender")){
            var warrant=Law.local(p,t);
            return warrant!=null&&Law.arrest(p,warrant)?1:0;
        }
        if(action.equals("town")){
            tell(p,t.location()+" · "+t.plan.size+" · "+Region.industry(current));
            tell(p,"Prosperity "+current.counts().getOrDefault("prosperity",0)+" / 100 · New settlers "+current.counts().getOrDefault("settlers",0));
            tell(p,"Last shipment · "+current.claims().getOrDefault("caravan","Waiting for a second town"));
            var scarce=Market.goods.values().stream().filter(g->g.tier()==0&&current.stock(g)*5<g.capacity())
                .map(Market.Good::title).limit(5).toList();
            tell(p,"Shortages · "+(scarce.isEmpty()?"None":String.join(", ",scarce)));
            links(p,"guild","land","access","works","court","map");
            return 1;
        }
        if(Law.local(p,t)!=null&&!action.equals("fine")){tell(p,"Clear your local warrant at /ages court.");return 0;}
        var next=current.copy(current.day());
        var purse=new Purse(p);
        String result=act(p,t,next,purse,action,arg);
        if(result!=null){if(!result.isEmpty())tell(p,result);return result.isEmpty()?1:0;}
        purse.commit();
        next.save(w,t);
        Commerce.record(p,t,next);
        tell(p,t.name+" · "+action+" recorded · "+purse.balance()+" nickel remaining.");
        return 1;
    }
    static String act(ServerPlayer p,Town t,Ledger b,Purse purse,String action,String arg){
        var c=b.counts();
        var m=b.claims();
        String id=p.getStringUUID();
        if(action.equals("fine")){
            var a=Law.local(p,t);
            if(a==null||a.held()||a.crime().nights!=1)return "No eligible minor charge.";
            String error=purse.pay(24);
            if(error!=null)return error;
            Law.save(p.level(),a,true);
            return null;
        }
        if(action.equals("access")){
            if(arg.equals("clear")){
                m.keySet().removeIf(k->HomeAccess.townGrant(k,id));
                return null;
            }
            tell(p,"Town plot · /ages invite Name for doors and gates. /ages helper Name adds beds, storage and workstations.");
            tell(p,"/ages trust Name allows building too. Each new grant replaces the old home grant.");
            tell(p,"/ages partner Name is for workshop supply and production only.");
            tell(p,"/ages revoke Name removes home and workshop grants here. /ages access clear removes everyone.");
            m.forEach((k,v)->{if(HomeAccess.townGrant(k,id))tell(p,k.split("[.]")[0]+" · "+v);});
            return "";
        }
        if(action.equals("revoke")){
            m.entrySet().removeIf(e->HomeAccess.townGrant(e.getKey(),id)&&e.getValue().equalsIgnoreCase(arg));
            return null;
        }
        if(action.equals("trust")||action.equals("invite")||action.equals("helper")||action.equals("partner")){
            if(!action.equals("partner")&&m.entrySet().stream().noneMatch(e->e.getKey().startsWith("plot.")&&e.getValue().equals(id)))return "Buy a homestead first.";
            if(action.equals("partner")&&!m.containsKey("firm."+id))return "Open a workshop first.";
            var other=p.level().getServer().getPlayerList().getPlayerByName(arg);
            if(other==null||other==p)return "Name another online player.";
            HomeAccess.grant(m,id,other.getStringUUID(),other.getGameProfile().name(),action);
            tell(other,"Access granted · "+action+" in "+t.name+" by "+p.getGameProfile().name());
            return null;
        }
        if(action.equals("land")){
            int open=t.openPlots(b);
            tell(p,"Homesteads · "+open+" open for purchase or owned · "+(t.plots.size()-open)+" expansion sites");
            for(int i=0;i<open;i++){
                var plot=t.plots.get(i);
                tell(p,"#"+(i+1)+" · "+(plot.east()-plot.west()+1)+" x "+(plot.south()-plot.north()+1)+" · "+t.coords(plot.sign())+" · "+m.getOrDefault("name.plot."+i,"100 nickel"));
            }
            return "";
        }
        if(action.equals("works")||action.equals("fund")){
            var projects=Works.NAMES;
            if(action.equals("works")){
                tell(p,"Council · "+c.getOrDefault("works",0)+" works. Each needs three pledges of 20 nickel and 4 bricks. Each pair expands smith stock and can release land.");
                for(String name:projects)if(c.containsKey("built."+name)){
                    int i=projects.indexOf(name);
                    String site=i<t.plan.district.projects.size()?t.coords(t.at(t.plan.district.projects.get(i),0,1,0)):"no free site";
                    tell(p,name+" · funded · "+site+(c.containsKey("raised."+name)?" · built":""));
                }
                else links(p,"Pledge "+name+" "+c.getOrDefault("pledge."+name,0)+"/3=fund "+name);
                return "";
            }
            if(!projects.contains(arg)||c.containsKey("built."+arg))return "Choose an unfinished project.";
            if(!purse.take(Market.goods.get("brick").item(),4))return "Bring four bricks.";
            String error=purse.pay(20);
            if(error!=null)return error;
            if(c.merge("pledge."+arg,1,Integer::sum)==3){
                c.put("built."+arg,1);c.merge("works",1,Integer::sum);
                m.put("patron."+arg,p.getGameProfile().name());
                tell(p,arg+" completed. Settlers can move in at dawn.");
                if(c.get("works")%2==0)tell(p,"Land register · "+t.openPlots(b)+" surveyed deeds.");
            }
            return null;
        }
        String owner=id;
        if(!arg.isEmpty()&&(action.equals("supply")||action.equals("make")||action.equals("guild"))){
            var target=p.level().getServer().getPlayerList().getPlayerByName(arg);
            if(target==null||!m.containsKey("partner."+target.getStringUUID()+"."+id))return "No partnership with that online owner.";
            owner=target.getStringUUID();
        }
        String key="firm."+owner;
        String career=m.getOrDefault(key,m.get("craft."+owner));
        Craft role=career==null?null:Craft.valueOf(career);
        if(action.equals("career")){
            if(m.containsKey(key))return "Your workshop determines your profession.";
            for(var choice:Craft.values())if(choice.name().equals(arg)){
                m.put("craft."+id,arg);
                return null;
            }
            return "Choose a profession at /ages guild.";
        }
        int materials=c.getOrDefault(key+".raw",0),goods=c.getOrDefault(key+".stock",0);
        if(action.equals("guild")){
            if(!m.containsKey(key)){
                tell(p,"Choose a trade and work a shift once per dawn. Charter a permanent workshop for 60 nickel.");
                links(p,"Smith=career blacksmith","Farmer=career farmer","Butcher=career butcher","Baker=career baker","Inn=career innkeeper");
                links(p,"Merchant=career merchant","Carpenter=career carpenter","Tanner=career tanner","Watch=career guard","Hunter=career hunter");
            }
            if(role!=null){
                tell(p,role+" · 2 "+role.material().title()+" per batch · "+role.output().title()+" · "+c.getOrDefault("skill."+id+"."+role,0)+" shifts");
                if(!m.containsKey(key))links(p,"Work shift=shift","Charter 60 n=charter");
                else{
                    tell(p,"Supplies "+materials+" · Finished "+goods+" · Staff shifts "+c.getOrDefault(key+".staff",0));
                    String suffix=owner.equals(id)?"":" "+arg;
                    links(p,"Supply 4=supply"+suffix,"Produce=make"+suffix);
                    if(owner.equals(id))links(p,"Collect goods=collect","Hire 3 shifts for 6 n=hire","Work shift=shift","access");
                }
            }
            return "";
        }
        if(role==null)return "Choose a profession at /ages guild.";
        if(!role.output().unlocked(p))return role.output().requires()+" first.";
        if(action.equals("shift")){
            if(m.containsKey("shift."+id))return "Come back at dawn.";
            if(!purse.take(role.material().item(),2))return "Bring two "+role.material().title()+".";
            int shifts=c.merge("skill."+id+"."+role,1,Integer::sum);
            int pay=role.material().value()*2+2+Math.min(3,shifts/5)+(c.containsKey("built.guildhall")?2:0);
            if(!purse.earn(pay))return Purse.FULL;
            m.put("shift."+id,career);
            b.change(role.output(),1);
            tell(p,"Shift complete · earned "+pay+" nickel.");
            return null;
        }
        if(action.equals("charter")&&!m.containsKey(key)){
            m.put(key,career);
            return purse.pay(60);
        }
        if(!m.containsKey(key))return "Charter a workshop first.";
        switch(action){
            case "supply"->{
                if(materials>60||!purse.take(role.material().item(),4))return "Need four materials and space in the store.";
                c.put(key+".raw",materials+4);
            }
            case "make"->{
                if(!batch(c,key))return "Need two inputs and space for the product.";
            }
            case "hire"->{
                if(c.getOrDefault(key+".staff",0)>27)return "At most thirty shifts in advance.";
                c.merge(key+".staff",3,Integer::sum);
                return purse.pay(6);
            }
            case "collect"->{
                if(goods==0)return "No goods ready.";
                if(!purse.give(role.output().item(),goods))return Purse.FULL;
                c.remove(key+".stock");
            }
            default->{return "Use /ages for the town circular.";}
        }
        return null;
    }
    static boolean batch(Map<String,Integer> c,String key){
        if(c.getOrDefault(key+".raw",0)<2||c.getOrDefault(key+".stock",0)>=32)return false;
        c.merge(key+".raw",-2,Integer::sum);
        c.merge(key+".stock",1,Integer::sum);
        return true;
    }
    static void production(Ledger b){
        b.claims().keySet().removeIf(k->k.startsWith("shift."));
        var c=b.counts();
        for(String key:b.claims().keySet())if(key.startsWith("firm.")&&c.getOrDefault(key+".staff",0)>0&&batch(c,key))
            c.merge(key+".staff",-1,Integer::sum);
    }
}
