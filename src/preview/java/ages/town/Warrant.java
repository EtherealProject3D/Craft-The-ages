package ages.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;

record Warrant(String user,String name,String town,String place,BlockPos square,BlockPos cell,
               Crime crime,long issued,long release,long deadline){
    enum Crime {
        THEFT("Petty theft",1), LIVESTOCK("Livestock theft",2), ASSAULT("Assault",1), AGGRAVATED("Aggravated assault",2), GUARD_ATTACK("Assault on the watch",3), MURDER("Murder",0), TRESPASS("Trespass",1), DAMAGE("Property damage",1);
        final String title;
        final int nights;
        Crime(String title,int nights){this.title=title;this.nights=nights;}
        int severity(){return nights==0?4:nights;}
        String sentence(){return nights==0?"Capital sentence · return to world spawn":nights+(nights==1?" night":" nights");}
    }
    static final Codec<Warrant> CODEC=RecordCodecBuilder.create(i->i.group(
        Codec.STRING.fieldOf("user").forGetter(Warrant::user),
        Codec.STRING.fieldOf("name").forGetter(Warrant::name),
        Codec.STRING.fieldOf("town").forGetter(Warrant::town),
        Codec.STRING.fieldOf("place").forGetter(Warrant::place),
        BlockPos.CODEC.fieldOf("square").forGetter(Warrant::square),
        BlockPos.CODEC.fieldOf("cell").forGetter(Warrant::cell),
        Codec.STRING.xmap(Crime::valueOf,Crime::name).fieldOf("crime").forGetter(Warrant::crime),
        Codec.LONG.fieldOf("issued").forGetter(Warrant::issued),
        Codec.LONG.fieldOf("release").forGetter(Warrant::release),
        Codec.LONG.fieldOf("deadline").forGetter(Warrant::deadline)
    ).apply(i,Warrant::new));

    static Warrant issue(ServerPlayer p,Town t,Crime crime){
        var square=new BlockPos(t.x-4,t.plan.base+1,t.z+1);
        int guard=Resident.Trade.GUARD.ordinal();
        var cell=t.has(Resident.Trade.GUARD)?t.at(t.plan.lots.get(guard),2,1,1):square;
        if(t.plan.layout>=15){
            var first=Architecture.cell(t,0);
            cell=first==null?square:first;
        }
        return new Warrant(p.getStringUUID(),p.getName().getString(),t.id,t.name,square,cell,
            crime,p.level().getGameTime(),0,0);
    }
    Warrant sentence(ServerLevel w){
        var config=ages.Ages.CONFIG;
        long limit=w.getGameTime()+1200L*(config.dayMinutes()+config.nightMinutes())*crime.nights;
        // Choose at arrest, not at issue. Two people can be wanted before either surrenders.
        BlockPos assigned=cell;
        if(!cell.equals(square)){
            w.getChunkAt(cell);
            Town t=Town.find(w,cell);
            if(t!=null&&t.plan.layout>=15&&t.id.equals(town)){
                assigned=square;
                for(int i=0;i<12;i++){
                    var candidate=Architecture.cell(t,i);
                    if(candidate==null)break;
                    if(Law.cases(w).values().stream().noneMatch(a->a.held()&&a.cell.equals(candidate))){
                        assigned=candidate;
                        break;
                    }
                }
            }
        }
        return new Warrant(user,name,town,place,square,assigned,crime,issued,
            Law.day(w)+crime.nights,limit);
    }
    Warrant atSquare(){return new Warrant(user,name,town,place,square,square,crime,issued,release,deadline);}
    boolean held(){return deadline!=0;}
    int reward(){return crime.severity()*4;}
    String key(){return user+"@"+town;}
}
