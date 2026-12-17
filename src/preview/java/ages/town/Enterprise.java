package ages.town;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import static ages.town.Resident.Trade.*;

// One franchise per surveyed trade per town. All changes, including wages,
// belong to the same unpublished Ledger copy as the matching stock movement.
final class Enterprise {
    record Material(String key,int units) {
        Market.Good good(){return Market.goods.get(key);}
        String label(){return units+" "+good().title();}
    }
    record Recipe(Resident.Trade role,Material first,Material second,Material product){
        List<Material> inputs(){return second==null?List.of(first):List.of(first,second);}
        String ingredients(){return first.label()+(second==null?"":" + "+second.label());}
        int cost(){return inputs().stream().mapToInt(m->m.good().value()*m.units()).sum();}
        boolean room(Ledger b){return b.stock(product.good())+product.units()<=product.good().capacity();}
        void publicBatch(Ledger b){
            if(!room(b)||inputs().stream().anyMatch(m->b.stock(m.good())<m.units()))return;
            for(var m:inputs())b.change(m.good(),-m.units());
            b.change(product.good(),product.units());
            byproduct(b);
        }
        void byproduct(Ledger b){
            if(role==BUTCHER)b.change(Market.goods.get("cow_hide"),2);
        }
    }
    static final List<Recipe> RECIPES=List.of(
        new Recipe(FARMER,new Material("wheat_seeds",2),null,new Material("wheat",6)),
        new Recipe(FARMSTEAD,new Material("wheat_seeds",2),null,new Material("wheat",6)),
        new Recipe(MILLER,new Material("wheat",4),null,new Material("flour",4)),
        new Recipe(WATERMILL,new Material("wheat",4),null,new Material("flour",4)),
        new Recipe(BAKER,new Material("flour",3),new Material("charcoal",1),new Material("bread",5)),
        new Recipe(BUTCHER,new Material("cow_carcass",1),null,new Material("beef",2)),
        new Recipe(TANNERY,new Material("cow_hide",2),null,new Material("leather",2)),
        new Recipe(INNKEEPER,new Material("beef",2),new Material("bread",1),new Material("cooked_beef",3)),
        new Recipe(SAWMILL,new Material("oak_log",2),null,new Material("oak_planks",8)),
        new Recipe(CARPENTER,new Material("oak_planks",8),null,new Material("chest",1)),
        new Recipe(SMITH,new Material("copper_ingot",3),new Material("charcoal",1),new Material("copper_pickaxe",1))
    );
    static Recipe recipe(Resident.Trade role){
        for(var r:RECIPES)if(r.role()==role)return r;
        return null;
    }
    static final int MAX_CASH=10000,WAGE=3,RENT=24,BUY=120;
    final Town town;
    final Recipe recipe;
    final Ledger book;
    final String prefix;
    Enterprise(Town town,Resident.Trade role,Ledger b){
        this.town=town;
        recipe=Objects.requireNonNull(recipe(role));
        book=b;
        prefix="shop."+role+".";
    }
    String get(String key){return book.claims().getOrDefault(prefix+key,"");}
    void set(String key,String value){
        if(value.isEmpty())book.claims().remove(prefix+key);
        else book.claims().put(prefix+key,value);
    }
    int num(String key){return book.counts().getOrDefault(prefix+key,0);}
    void put(String key,int value){book.counts().put(prefix+key,value);}
    void add(String key,int delta){put(key,Math.addExact(num(key),delta));}
    boolean active(){return !get("owner").isEmpty();}
    boolean owned(String user){return user.equals(get("owner"));}
    boolean manager(String user){return owned(user)||user.equals(get("partner"));}
    int cash(){return num("cash");}
    int days(){return get("until").isEmpty()?-1:(int)(Long.parseLong(get("until"))-book.day());}
    int ask(){return Math.max(1,(recipe.product.good().price(town,book)*(100+num("markup"))+50)/100);}
    int limit(){return Math.min(32,recipe.product.good().capacity());}
    void entry(String text){
        for(int i=5;i>0;i--)set("log"+i,get("log"+(i-1)));
        set("log0","Day "+(book.day()+1)+"   "+text);
    }
    void income(int amount,String text){
        add("cash",amount);
        if(amount>0)add("sales",amount);
        else add("cost",-amount);
        entry(text+"   "+(amount>0?"+":"")+amount+" n");
    }
    String skillKey(String user){return "training."+recipe.role+"."+user;}
    int skill(String user){return book.counts().getOrDefault(skillKey(user),0);}
    int pay(String user){return recipe.cost()+2+Math.min(5,skill(user))+(book.counts().containsKey("built.guildhall")?2:0);}
    void begin(String user,String name,boolean buy){
        set("owner",user);
        set("name",name);
        set("until",buy?"":Long.toString(Math.max(book.day(),Long.parseLong(get("until").isEmpty()?"0":get("until")))+7));
        add("cost",buy?BUY:RENT);
        entry(buy?"Merchant retired from ownership   -120 n":"Seven-day lease   -24 n");
    }
    String reserve(String user){return "return."+recipe.role+"."+user+".";}
    // Expired leases cannot hold the counter hostage. Return assets to the
    // previous owner in a separate account, even when the town was unloaded.
    void close(){
        String key=reserve(get("owner"));
        for(String item:List.of("cash","raw0","raw1","finished"))
            if(num(item)>0)book.counts().merge(key+item,num(item),Math::addExact);
        book.counts().keySet().removeIf(k->k.startsWith(prefix));
        book.claims().keySet().removeIf(k->k.startsWith(prefix));
    }
    void dismiss(){
        set("staff","");set("worker","");set("last","No employee");
    }
    static void death(ServerLevel w,Resident r){
        if(recipe(r.trade())==null)return;
        var t=Town.find(w,r.hometown());
        if(t==null)return;
        var b=w.getAttachedOrElse(Commerce.BOOKS,Map.of()).get(t.id);
        if(b==null)return;
        var e=new Enterprise(t,r.trade(),b.copy(b.day()));
        if(!e.get("staff").equals(r.getStringUUID()))return;
        e.entry(e.get("worker")+" has died. Hire a successor.");
        e.book.counts().remove("wages."+r.getStringUUID());
        e.dismiss();
        e.book.save(w,t);
    }
    String make(){
        var result=recipe.product;
        if(num("finished")+result.units()>limit())return "Collect or sell finished stock first.";
        var inputs=recipe.inputs();
        for(int i=0;i<inputs.size();i++)if(num("raw"+i)<inputs.get(i).units())return "Need "+inputs.get(i).label()+".";
        for(int i=0;i<inputs.size();i++)add("raw"+i,-inputs.get(i).units());
        add("finished",result.units());
        recipe.byproduct(book);
        return null;
    }
    // One staffed batch per dawn. Never buy part of a recipe or pay for a failed batch.
    private String produce(){
        if(get("staff").isEmpty())return "No employee";
        var inputs=recipe.inputs();
        int cost=0;
        int[] needed=new int[inputs.size()];
        for(int i=0;i<inputs.size();i++){
            var m=inputs.get(i);
            needed[i]=Math.max(0,m.units()-num("raw"+i));
            if(book.stock(m.good())<needed[i])return "Short of "+m.good().title();
            cost+=needed[i]*m.good().price(town,book);
        }
        if(num("finished")+recipe.product.units()>limit())return "Store full";
        if(cost>num("budget"))return "Raise buying budget";
        if(cost+WAGE>cash())return "Short of funds";
        for(int i=0;i<inputs.size();i++){
            book.change(inputs.get(i).good(),-needed[i]);
            add("raw"+i,needed[i]);
        }
        if(make()!=null)throw new IllegalStateException("Invalid morning batch");
        if(cost>0)income(-cost,"Materials");
        income(-WAGE,get("worker")+" earned wages");
        String pocket="wages."+get("staff");
        book.counts().merge(pocket,WAGE,Integer::sum);
        return "Made "+recipe.product.label();
    }
    private void wholesale(){
        var g=recipe.product.good();
        int price=ask(),till=book.till(town,recipe.role);
        if(price>g.price(town,book))return;
        int units=Math.min(num("finished"),Math.min(recipe.product.units(),g.capacity()/2-book.stock(g)));
        units=Math.min(units,Math.min(till/price,(MAX_CASH-cash())/price));
        if(units<=0)return;
        book.change(g,units);
        book.counts().put("till."+recipe.role,till-units*price);
        add("finished",-units);
        income(units*price,"Town bought "+units+" "+g.title());
    }
    private static void spend(Town t,Ledger b){
        for(var pocket:new ArrayList<>(b.counts().keySet())){
            if(!pocket.startsWith("wages.")||b.counts().get(pocket)<=0)continue;
            for(String key:List.of("bread","baked_potato","cooked_cod")){
                var g=Market.goods.get(key);
                int price=g.price(t,b);
                if(b.stock(g)<1||b.counts().get(pocket)<price)continue;
                b.change(g,-1);
                b.counts().merge(pocket,-price,Integer::sum);
                b.counts().put("till."+INNKEEPER,b.till(t,INNKEEPER)+price);
                b.counts().merge("local.spent",price,Integer::sum);
                break;
            }
        }
    }
    static void dawn(Town t,Ledger b){
        int activity=0;
        for(var plan:RECIPES){
            if(!t.has(plan.role))continue;
            var e=new Enterprise(t,plan.role,b);
            if(!e.get("until").isEmpty()&&e.days()<=0)e.close();
            if(!e.active()){
                plan.publicBatch(b);
                continue;
            }
            var status=e.produce();
            e.set("last",status);
            if(status.startsWith("Made"))activity++;
            e.wholesale();
        }
        spend(t,b);
        if(activity>0)b.counts().put("prosperity",Math.min(100,b.counts().getOrDefault("prosperity",0)+Math.min(3,activity)));
    }
}
