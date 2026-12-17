package ages.town;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import static ages.town.Enterprise.*;

// The screen contains only the current visitor's rows. Every button is
// rechecked against the committed ledger before either private copy is saved.
final class ShopBook {
    private final ServerPlayer player;
    private final Town town;
    private final Resident npc;
    private final String user;
    private final String name;
    private int tab=2,confirm=-1;
    private UUID candidate;
    private static final String[] TABS={"Employment","Stores","Staff","Accounts"};
    ShopBook(ServerPlayer player,Town town,Resident r){
        this.player=player;
        this.town=town;
        npc=r;
        user=player.getStringUUID();
        name=r.getName().getString().split(" · ",2)[0];
    }
    private List<ServerPlayer> partners(){
        return player.level().players().stream().filter(p->!p.getUUID().equals(player.getUUID())&&!p.isSpectator()
            &&p.distanceToSqr(npc)<=32*32).sorted(Comparator.comparing(ServerPlayer::getStringUUID)).toList();
    }
    private ServerPlayer selected(){
        return partners().stream().filter(p->p.getUUID().equals(candidate)).findFirst().orElse(null);
    }
    private String contract(Enterprise e){
        if(!e.active())return "Guild shop";
        return (e.owned(user)?"You":e.get("name"))+(e.days()<0?" · owner":" · "+e.days()+" days left");
    }
    private boolean pending(Enterprise e){
        String key=e.reserve(user);
        return e.book.counts().keySet().stream().anyMatch(k->k.startsWith(key));
    }
    void paint(TradeMenu menu,Ledger view,Purse purse,String message){
        var e=new Enterprise(town,npc.trade(),view);
        var plan=e.recipe;
        int shifts=e.skill(user);
        int score=Bonds.read(npc,player,town).score();
        boolean owner=e.owned(user);
        if(!e.manager(user))tab=2;
        menu.row(1,Items.LECTERN,plan.role().title+"  /  "+town.name,contract(e),TABS[tab-2],
            plan.ingredients()+"  →  "+plan.product().label(),purse.balance()+" n");
        for(int i=0;i<(e.manager(user)?4:1);i++)menu.row(i+2,Items.PAPER,TABS[i]);
        menu.row(47,Items.SPRUCE_DOOR,"Shop");
        menu.row(49,Items.PAPER,message);
        if(tab==2){
            menu.row(10,plan.product().good().item(),"Work shift  +"+e.pay(user)+" n",
                shifts+" shifts · "+(shifts>=5?"Master":shifts>=3?"Journeyman":"Apprentice"),
                "Supply one batch. Shares the daily guild shift.","The town receives the finished goods.");
            menu.row(11,Items.BOOK,name,"Trust "+score+"/6 · "+(e.book.claims().containsKey("shift."+user)?"Shift done":"Shift open"),
                "Earn trust by talking and working on different days.");
            if(!e.active()||owner){
                if(!e.active()||e.days()>0)menu.row(12,Items.CLOCK,confirm==12?"Confirm 24 n":(owner?"Renew":"Lease")+"  7 days · 24 n",
                    owner?"Adds 7 days":"1 shift · 3 trust","Includes this counter's featured product.");
                if(!e.active()||e.days()>0)menu.row(13,Items.GOLD_INGOT,confirm==13?"Confirm 120 n":"Buy shop  120 n",
                    "3 shifts · 5 trust","The merchant retires as owner and stays at the counter.","No refund for unused lease days.");
            }
            if(owner)menu.row(14,Items.OAK_DOOR,confirm==14?"Confirm surrender":"Give up shop",
                "No refund for the deed","Reclaim remaining cash and inventory here.");
            if(pending(e))menu.row(15,Items.CHEST,"Recover assets","From a previous contract","Make room for all remaining goods and change.");
            menu.row(48,Items.MAP,"Local prosperity "+view.counts().getOrDefault("prosperity",0)+"/100   ·   "+Region.industry(view)+"   ·   "+plan.product().good().title()+" "+view.stock(plan.product().good())+" in town");
        }else if(tab==3){
            int i=0;
            for(var m:plan.inputs()){
                menu.row(10+i,m.good().item(),"Store "+m.label(),e.num("raw"+i)+" / 64 stored",
                    "Town stock "+view.stock(m.good())+" · "+m.good().price(town,view)+" n each");
                i++;
            }
            menu.row(12,Items.CRAFTING_TABLE,"Make a batch",plan.product().label(),
                plan.role()==Resident.Trade.BUTCHER?"The town tannery receives two hides.":"Uses materials in the shop.");
            if(owner){
                menu.row(13,plan.product().good().item(),"Collect goods",e.num("finished")+" / "+e.limit()+" finished");
                menu.row(14,Items.DYE.red(),"Lower price","-10% of market");
                menu.row(15,Items.DYE.lime(),"Raise price","+10% of market");
            }
            menu.row(48,Items.PAPER,"Price "+e.ask()+" n   ·   Market "+plan.product().good().price(town,view)+" n   ·   Adjustment "+e.num("markup")+"%   ·   "+e.num("finished")+" ready");
        }else if(tab==4){
            boolean hired=!e.get("staff").isEmpty();
            if(owner){
                menu.row(10,Items.BELL,hired?"End employment":"Hire "+name,"3 n per completed batch","One automatic batch at dawn. No advance fee.");
                menu.row(11,Items.GOLD_NUGGET,"Deposit 10 n","Shop funds "+e.cash()+" n");
                menu.row(12,Items.DYE.red(),"Reduce budget","-5 n per day");
                menu.row(13,Items.DYE.lime(),"Increase budget","+5 n per day","Buy missing inputs from town stock at dawn.");
                var chosen=selected();
                menu.row(14,Items.COMPASS,"Next partner",chosen==null?"Players within 32 blocks":chosen.getGameProfile().name());
                menu.row(15,Items.WRITABLE_BOOK,!e.get("partner").isEmpty()?"Revoke "+e.get("partnerName"):"Appoint partner",
                    "Can supply and produce","No withdrawals, hiring or right to change prices.");
            }
            menu.row(48,Items.PAPER,(hired?e.get("worker"):"No employee")+"  ·  Budget "+e.num("budget")+" n  ·  "+(e.get("last").isEmpty()?"No report yet":e.get("last")));
        }else{
            if(owner){
                menu.row(10,Items.GOLD_NUGGET,"Withdraw 10 n","Funds "+e.cash()+" n");
                menu.row(11,Items.GOLD_INGOT,"Withdraw all","Funds "+e.cash()+" n");
            }
            menu.row(48,Items.PAPER,"Sales "+e.num("sales")+" n   ·   Costs "+e.num("cost")+" n   ·   Net "+(e.num("sales")-e.num("cost"))+" n");
            for(int i=0;i<6;i++)if(!e.get("log"+i).isEmpty())menu.row(20+i,Items.PAPER,e.get("log"+i));
        }
    }
    private String recover(Enterprise e,Purse purse){
        String key=e.reserve(user);
        var c=e.book.counts();
        if(!purse.earn(c.getOrDefault(key+"cash",0)))return Purse.FULL;
        int i=0;
        for(var m:e.recipe.inputs())if(!purse.give(m.good().item(),c.getOrDefault(key+"raw"+i++,0)))return Purse.FULL;
        if(!purse.give(e.recipe.product().good().item(),c.getOrDefault(key+"finished",0)))return Purse.FULL;
        c.keySet().removeIf(k->k.startsWith(key));
        return null;
    }
    private String train(Enterprise e,Purse purse){
        var b=e.book;
        var plan=e.recipe;
        if(b.claims().containsKey("shift."+user))return "One shift per town day.";
        if(!plan.room(b))return "Town stock is full.";
        int pay=e.pay(user);
        if(b.till(town,npc.trade())<pay)return "Town payroll spent for today.";
        for(var m:plan.inputs())if(!purse.take(m.good().item(),m.units()))return "Bring "+plan.ingredients()+".";
        if(!purse.earn(pay))return Purse.FULL;
        b.change(plan.product().good(),plan.product().units());
        plan.byproduct(b);
        b.counts().put("till."+npc.trade(),b.till(town,npc.trade())-pay);
        b.counts().merge(e.skillKey(user),1,Integer::sum);
        b.claims().put("shift."+user,npc.trade().name());
        return null;
    }
    boolean working(int slot){return tab==2&&slot==10;}
    void stale(){confirm=-1;}
    String act(int slot,Ledger next,Purse purse){
        var e=new Enterprise(town,npc.trade(),next);
        boolean confirmed=confirm==slot;
        confirm=-1;
        if(!Bonds.clear(player,town))return "Resolve local charges first.";
        if(slot>=2&&slot<=5&&(slot==2||e.manager(user))){
            tab=slot;
            return TABS[tab-2];
        }
        if(tab==2){
            if(slot==10)return train(e,purse);
            if(slot==15&&pending(e))return recover(e,purse);
            if(slot==14&&e.owned(user)){
                if(!confirmed){confirm=slot;return "Click again to give up your shop.";}
                e.close();
                return null;
            }
            if((slot==12||slot==13)&&(!e.active()||e.owned(user)&&e.days()>0)){
                if(pending(e))return "Recover unclaimed assets first.";
                boolean purchase=slot==13;
                if(slot==12&&e.days()>7)return "Renew during the final week.";
                if(!e.active()||purchase){
                    if(e.skill(user)<(purchase?3:1)||Bonds.read(npc,player,town).score()<(purchase?5:3))
                        return "More shifts or trust needed.";
                }
                if(!confirmed){confirm=slot;return "Click again to sign the contract.";}
                String err=purse.pay(purchase?BUY:RENT);
                if(err!=null)return err;
                e.begin(user,player.getGameProfile().name(),purchase);
                tab=3;
                return null;
            }
            return "Choose a contract or work a shift.";
        }
        if(!e.manager(user))return "No management rights.";
        if(tab==3){
            if(slot==10||slot==11&&e.recipe.second()!=null){
                int i=slot-10;
                var m=e.recipe.inputs().get(i);
                if(e.num("raw"+i)+m.units()>64)return "Store full.";
                if(!purse.take(m.good().item(),m.units()))return "Bring "+m.label()+".";
                e.add("raw"+i,m.units());
                return null;
            }
            if(slot==12){
                String error=e.make();
                if(error==null)e.entry(player.getGameProfile().name()+" made "+e.recipe.product().label());
                return error;
            }
        }
        if(!e.owned(user))return "Only the owner can do that.";
        if(tab==3){
            if(slot==13){
                if(e.num("finished")==0)return "No finished goods.";
                if(!purse.give(e.recipe.product().good().item(),e.num("finished")))return Purse.FULL;
                e.entry("Collected "+e.num("finished")+" goods");
                e.put("finished",0);
                return null;
            }
            if(slot==14||slot==15){
                e.put("markup",Math.clamp(e.num("markup")+(slot==14?-10:10),-30,50));
                return null;
            }
        }
        if(tab==4){
            if(slot==10){
                if(e.get("staff").isEmpty()){
                    e.set("staff",npc.getStringUUID());
                    e.set("worker",name);
                    e.set("last","Awaiting dawn");
                    e.entry("Hired "+name);
                }else{
                    e.entry("Released "+e.get("worker"));
                    e.dismiss();
                }
                return null;
            }
            if(slot==11){
                if(e.cash()+10>MAX_CASH)return "Withdraw funds first.";
                String error=purse.pay(10);
                if(error!=null)return error;
                e.add("cash",10);
                e.entry("Deposit   +10 n");
                return null;
            }
            if(slot==12||slot==13){
                e.put("budget",Math.clamp(e.num("budget")+(slot==12?-5:5),0,100));
                return null;
            }
            if(slot==14){
                var list=partners();
                if(list.isEmpty()){candidate=null;return "No other player nearby.";}
                candidate=list.get((list.indexOf(selected())+1)%list.size()).getUUID();
                return "Selected "+selected().getGameProfile().name();
            }
            if(slot==15){
                if(!e.get("partner").isEmpty()){
                    e.entry("Revoked "+e.get("partnerName"));
                    e.set("partner","");e.set("partnerName","");
                }else{
                    var p=selected();
                    if(p==null)return "Select a nearby player first.";
                    e.set("partner",p.getStringUUID());
                    e.set("partnerName",p.getGameProfile().name());
                    e.entry("Appointed "+e.get("partnerName"));
                }
                candidate=null;
                return null;
            }
        }
        if(tab==5&&(slot==10||slot==11)){
            int amount=slot==10?10:e.cash();
            if(amount<=0||amount>e.cash())return "Insufficient funds.";
            if(!purse.earn(amount))return Purse.FULL;
            e.add("cash",-amount);
            e.entry("Withdrawal   -"+amount+" n");
            return null;
        }
        return "Select a task.";
    }
}
