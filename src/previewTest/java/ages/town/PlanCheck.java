package ages.town;

import java.util.*;
import ages.forest.TreeForm;
import ages.forest.FallPlan;

public final class PlanCheck {
    private static void terrain(){
        var size=District.Size.CITY;
        java.util.function.IntBinaryOperator bank=(x,z)->94;
        if(TerrainSurvey.site(size,2,63,319,bank,(x,z)->x==5?98:94).isPresent())
            throw new AssertionError("Market square crosses a raised river");
        if(TerrainSurvey.site(size,2,63,319,(x,z)->z>0?104:94,bank).isPresent())
            throw new AssertionError("Cliff across market square");
        if(TerrainSurvey.site(size,2,63,113,bank,bank).isPresent())
            throw new AssertionError("Insufficient headroom");
        java.util.function.IntBinaryOperator plateau=(x,z)->301;
        var high=TerrainSurvey.site(size,2,290,400,plateau,plateau).orElseThrow();
        if(high.base!=301 || high.layout!=Plan.CURRENT)throw new AssertionError("Custom world height");
        var flat=TerrainSurvey.site(size,2,63,319,bank,bank).orElseThrow();
        if(flat.size!=size)throw new AssertionError("Unnecessary downsizing");
        java.util.function.IntBinaryOperator shelf=(x,z)->Math.max(Math.abs(x),Math.abs(z))>49?40:94;
        var smaller=TerrainSurvey.site(size,2,63,319,shelf,shelf).orElseThrow();
        var copy=new Plan(smaller.heights.clone(),smaller.seed,smaller.sea,smaller.layout,smaller.size);
        if(smaller.radius>=flat.radius || !copy.lots.equals(smaller.lots)
                || !copy.district.sites.equals(smaller.district.sites) || !copy.paving.equals(smaller.paving))
            throw new AssertionError("Shelf settlement did not shrink or reload");
        System.out.println("Terrain survey passed: river, cliff, ceiling, plains, shelf and reload");
    }
    private static void streets(){
        for(int scenario=0;scenario<4;scenario++){
            int index=scenario;
            java.util.function.IntBinaryOperator land=(x,z)->switch(index){
                case 0 -> x==District.WALL&&z==17?65:82;
                case 1 -> x< -50?89:82;
                case 2 -> x==District.WALL+5?90:82;
                default -> 82;
            };
            var result=TerrainSurvey.site(District.Size.CITY,2,63,319,land,
                index==3?(x,z)->x==District.WALL&&z==3?85:82:land).orElseThrow();
            if(result.size==District.Size.CITY)throw new AssertionError("Unsafe fort "+scenario);
        }
        int total=0,slabs=0,stairs=0;
        for(int seed=0;seed<35;seed++){
            int k=seed;
            java.util.function.IntBinaryOperator rolling=(x,z)->83+(int)(3*Math.sin((x+3*k)/8.)+2*Math.cos((z-k)/9.));
            var result=TerrainSurvey.site(District.Size.MARKET,seed,63,319,rolling,rolling);
            if(result.isEmpty())continue;
            var p=result.get();
            var saved=new Plan(p.heights.clone(),p.seed,p.sea,p.layout,p.size);
            if(!saved.rises.equals(p.rises)||!saved.paving.equals(p.paving))throw new AssertionError("Street drift");
            var reachable=new HashSet<Plan.Point>();
            var todo=new ArrayDeque<Plan.Point>();
            todo.add(new Plan.Point(0,0));
            while(!todo.isEmpty()){
                var at=todo.remove();
                if(!reachable.add(at))continue;
                for(var step:District.AXES){
                    var to=new Plan.Point(at.x()+step[0],at.z()+step[1]);
                    if(!p.paving.containsKey(to))continue;
                    int delta=p.paving.get(to)-p.paving.get(at);
                    if(delta==0||delta==1&&p.rises.containsKey(at)||delta== -1&&p.rises.containsKey(to))todo.add(to);
                }
            }
            var lots=new ArrayList<>(p.lots);
            for(var site:p.district.sites)lots.add(site.lot());
            for(var l:lots){
                var door=l.point(0,-1);
                if(!reachable.contains(door)||p.rises.containsKey(door)||p.paving.get(door)!=l.y())
                    throw new AssertionError("Unwalkable landing "+seed+" "+l);
            }
            for(var r:p.rises.values())if(r.stair())stairs++;else slabs++;
            total++;
        }
        if(total<10||stairs==0||slabs==0)throw new AssertionError("Insufficient road samples");
        System.out.println("Preview 2 walkable approaches: "+total+" plans, "+slabs+" slabs, "+stairs+" stairs");
    }
    private static void districts(){
        var sizes=new TreeSet<String>();
        var all=EnumSet.noneOf(District.Use.class);
        var features=EnumSet.noneOf(Commons.Kind.class);
        var roofs=EnumSet.noneOf(District.Roof.class);
        var homes=EnumSet.noneOf(District.Roof.class);
        for(var size:District.Size.values()){
            if(size==District.Size.LEGACY)continue;
            int stride=2*size.radius/Plan.STEP+1,accepted=0;
            for(int seed=0;seed<40;seed++){
                int[] h=new int[stride*stride];
                for(int i=0;i<h.length;i++){
                    double rise=Math.sin(i%stride*.37+seed)*5+Math.cos(i/stride*.26+seed)*6;
                    h[i]=seed%3==0?73:71+(int)rise;
                }
                var p=new Plan(h,seed,63,11,size);
                var district=p.district;
                if(district==null||!district.viable())continue;
                accepted++;
                var copy=new Plan(h.clone(),seed,63,11,size);
                var previous=new Plan(h.clone(),seed,63,9,size);
                var saved=new Plan(h.clone(),seed,63,10,size);
                if(!previous.lots.equals(p.lots)||!previous.paving.equals(p.paving)
                    ||!previous.district.sites.equals(saved.district.sites)||!previous.district.gates.equals(district.gates)
                    ||!saved.extras.equals(p.extras)||saved.district.sites.size()!=district.sites.size())
                    throw new AssertionError("Unexpected street or plot change");
                for(int i=0;i<district.sites.size();i++){
                    var a=saved.district.sites.get(i);
                    var b=district.sites.get(i);
                    if(a.use()!=District.Use.PLOT){
                        if(!a.equals(b))throw new AssertionError("Moved building "+a);
                        continue;
                    }
                    var l=b.lot();
                    if(!a.lot().expanded(l.span(),l.depth(),0).equals(l)||l.span()<3||l.depth()<7)
                        throw new AssertionError("Moved homestead "+a);
                    sizes.add((l.span()*2+1)+"x"+(l.depth()+1));
                }
                var row=EnumSet.noneOf(District.Roof.class);
                for(var site:district.sites){
                    roofs.add(site.roof());
                    if(site.use()==District.Use.TOWNHOUSE){
                        homes.add(site.roof());
                        if(!row.add(site.roof()))throw new AssertionError("Repeated townhouse before all variants "+seed);
                        if(row.size()==4)row.clear();
                    }
                }
                if(!district.sites.equals(copy.district.sites)||!district.gates.equals(copy.district.gates)
                        ||!p.paving.equals(copy.paving)||district.total()>size.target)
                    throw new AssertionError("District changed on reload "+size+" "+seed);
                var roads=new HashSet<Plan.Point>();
                var queue=new ArrayDeque<Plan.Point>();
                queue.add(new Plan.Point(0,0));
                while(!queue.isEmpty()){
                    var a=queue.remove();
                    if(!roads.add(a))continue;
                    for(var step:District.AXES){
                        var b=new Plan.Point(a.x()+step[0],a.z()+step[1]);
                        if(p.paving.containsKey(b)&&Math.abs(p.paving.get(a)-p.paving.get(b))<=1)queue.add(b);
                    }
                }
                var used=new HashSet<Plan.Point>();
                for(var l:p.lots){
                    for(int u=-l.span()-1;u<=l.span()+1;u++)
                        for(int v=-2;v<=l.depth()+1;v++)used.add(l.point(u,v));
                    if(l.wing()!=0){
                        int start=l.wingStart(l.equals(p.lots.get(1)));
                        for(int i=l.span()+2;i<=Math.abs(l.outer())+1;i++)
                            for(int v=start-1;v<=start+5;v++)used.add(l.point(Integer.signum(l.wing())*i,v));
                    }
                }
                for(var site:district.sites){
                    all.add(site.use());
                    var l=site.lot();
                    if(!roads.contains(l.point(0,-1)))throw new AssertionError("Disconnected "+site+" "+seed);
                    for(int u=-l.span()-1;u<=l.span()+1;u++)for(int v=-2;v<=l.depth()+1;v++){
                        var pt=l.point(u,v);
                        if(!used.add(pt)||Math.max(Math.abs(pt.x()),Math.abs(pt.z()))>size.radius
                            ||v>=0&&p.paving.containsKey(pt))throw new AssertionError("Overlap at "+pt+" "+seed);
                    }
                }
                if(!copy.extras.equals(p.extras)||!previous.extras.isEmpty())
                    throw new AssertionError("Unstable landscaping or changed an old save");
                for(var feature:p.extras){
                    features.add(feature.kind());
                    var l=feature.plot();
                    if(!feature.extension()&&feature.kind()!=Commons.Kind.GROVE&&
                            !roads.contains(l.point(0,-1)))throw new AssertionError("No access to "+feature);
                    if(feature.extension()&&!used.contains(l.point(0,0)))throw new AssertionError("Detached room");
                    for(int v=feature.extension()?1:0;v<=l.depth();v++)for(int u=-l.span();u<=l.span();u++){
                        var pt=l.point(u,v);
                        int limit=size==District.Size.CITY?District.WALL-6:size.radius-1;
                        if(feature.extension()&&v==1){
                            if(!used.contains(pt))throw new AssertionError("Missing eave at "+pt);
                        }else if(!used.add(pt))throw new AssertionError("Overlap "+feature+" / "+pt);
                        if(p.paving.containsKey(pt)||Math.max(Math.abs(pt.x()),Math.abs(pt.z()))>limit||
                                !p.clearance.contains(pt)||Math.abs(p.height(pt.x(),pt.z())-l.y())>2)
                            throw new AssertionError("Outside free area "+feature+" at "+pt);
                    }
                }
                for(var g:district.gates){
                    var mid=new Plan.Point(g.dx()*District.WALL+g.dz()*g.shift(),g.dz()*District.WALL-g.dx()*g.shift());
                    if(!roads.contains(mid))throw new AssertionError("Gate without road "+seed);
                }
            }
            if(accepted==0)throw new AssertionError("No settlements for "+size);
            System.out.println("Verified "+accepted+" "+size+" plans");
        }
        if(sizes.size()<3)throw new AssertionError("Not enough plot sizes "+sizes);
        System.out.println("Verified homestead footprints "+sizes);
        if(features.size()!=Commons.Kind.values().length)throw new AssertionError("Missing detail "+features);
        System.out.println("Verified connected extensions and reserved space for "+features);
        if(roofs.size()!=5||homes.size()!=4)throw new AssertionError("Roof coverage "+roofs+" / "+homes);
        System.out.println("Verified all five roof shapes, four townhouse variants and Preview 9 plot locations");
        if(all.size()!=24)throw new AssertionError("Prototype coverage "+all);
        System.out.println("Verified all 24 district uses across 200 additional surveys");
    }
    static void zoning(){
        for(var size:District.Size.values()){
            if(size==District.Size.LEGACY)continue;
            int stride=2*size.radius/Plan.STEP+1,plans=0,plots=0,area=0,barns=0,near=0;
            for(int seed=0;seed<30;seed++){
                int[] h=new int[stride*stride];
                for(int i=0;i<h.length;i++)h[i]=seed%2==0?73:72+(int)(4*Math.sin(i%stride*.29+seed)+3*Math.cos(i/stride*.23));
                var p=new Plan(h,seed,63,12,size);
                if(p.district==null||!p.district.viable())continue;
                var copy=new Plan(h,seed,63,12,size);
                if(!p.lots.equals(copy.lots)||!p.district.sites.equals(copy.district.sites)||!p.paving.equals(copy.paving))
                    throw new AssertionError("Unstable survey");
                plans++;
                var occupied=new HashSet<Plan.Point>();
                var lots=new ArrayList<>(p.lots);
                lots.addAll(p.district.gardens);
                lots.addAll(p.district.projects);
                for(var site:p.district.sites){
                    lots.add(site.lot());
                    if(site.use()==District.Use.PLOT){
                        plots++;
                        area+=(site.lot().span()*2+1)*(site.lot().depth()+1);
                    }
                }
                for(var l:lots)for(int v=0;v<=l.depth();v++)for(int u=-l.span();u<=l.span();u++){
                    if(!occupied.add(l.point(u,v))||p.paving.containsKey(l.point(u,v)))throw new AssertionError("Zoning overlap "+size+" "+seed);
                }
                if(p.lots.size()>12){
                    barns++;
                    var barn=p.lots.get(12);
                    var butcher=p.lots.get(6);
                    if(Math.hypot(barn.x()-butcher.x(),barn.z()-butcher.z())<40)near++;
                }
            }
            System.out.println("Zoning "+size+" "+plans+" surveys "+plots+" deeds, mean area "+area/Math.max(1,plots)+", butcher within 40 of barn "+near+"/"+barns);
            if(plans==0||plots<plans*switch(size){case HAMLET->1;case VILLAGE->2;case MARKET->3;case BOROUGH->5;case CITY->7;default->0;}||near*4<barns*3)throw new AssertionError("Sparse district "+size);
        }
    }
    private static void landing(){
        int count=0;
        for(int length=2;length<=19;length++){
            if(FallPlan.fit(length,i->i==1?2:0).isPresent()||FallPlan.fit(length,i->-25).isPresent())
                throw new AssertionError("Wall or drop accepted");
            var flat=FallPlan.fit(length,i->0).orElseThrow();
            if(flat.slope()!=0||flat.rise(length)!=0)throw new AssertionError("Flat landing");
            if(FallPlan.fit(length,i->-i/2).isPresent())throw new AssertionError("Unsupported ledge");
            var bank=FallPlan.fit(length,i->Math.floorDiv(-i,2)).orElseThrow();
            if(bank.rise(length)>0)throw new AssertionError("Slope");
            for(int at=2;at<=length;at++){
                int rock=at;
                var plan=FallPlan.fit(length,i->i==rock?1:0).orElseThrow();
                if(plan.rise(rock)!=1||plan.offset(rock)!=0)throw new AssertionError("Missed support");
                for(int i=1;i<=length;i++){
                    double y=plan.rise(i)+plan.offset(i)*.25;
                    if(Math.abs(y-i*plan.slope())>.126||plan.offset(i)<-2||plan.offset(i)>1)
                        throw new AssertionError("Log discontinuity");
                }
                count++;
            }
        }
        System.out.println("Checked "+count+" obstacle landings, flat ground, walls and drops");
    }
    private static void forests(){
        int checked=0;
        for(var species:TreeForm.Species.values())for(int seed=0;seed<100;seed++){
            int height=0,girth=0;
            for(int age=1;age<=3;age++){
                var tree=new TreeForm(species,seed,age);
                int width=tree.parts.get(new TreeForm.Cell(0,0,0)).scale();
                if(tree.height<=height||width<=girth||!tree.parts.equals(new TreeForm(species,seed,age).parts))
                    throw new AssertionError("Tree growth "+species+" "+seed);
                height=tree.height;girth=width;
                tree.parts.forEach((pos,part)->{
                    if(Math.abs(pos.x())>4||Math.abs(pos.z())>4||pos.y()<0||pos.y()>tree.height)
                        throw new AssertionError("Outside loaded area "+pos);
                    if(part.kind()==TreeForm.Kind.LEAF&&(part.scale()<1||part.scale()>6))
                        throw new AssertionError("Disconnected crown "+pos);
                });
                checked++;
            }
        }
        System.out.println("Checked "+checked+" repeatable tree forms, dimensions and leaf distances");
    }
    private static void newTowns(){
        int samples=0,terraces=0;
        var themes=new HashSet<Integer>();
        var storeSizes=new TreeSet<String>();
        for(var size:District.Size.values()){
            if(size==District.Size.LEGACY)continue;
            int d=2*size.radius/5+1;
            int[] plain=new int[d*d];Arrays.fill(plain,-61);
            for(int layout:new int[]{15,Plan.CURRENT})for(int seed=0;seed<12;seed++){
                var p=new Plan(plain,seed,-64,layout,size);
                int pubs=switch(size){case CITY->3;case BOROUGH,MARKET->2;default->1;};
                int inns=size==District.Size.BOROUGH||size==District.Size.CITY?1:0;
                if(p.district==null||!p.district.viable()||p.taverns.size()!=pubs||p.inns.size()!=inns)
                    throw new AssertionError("Venue capacity "+size+" "+seed);
                var all=new ArrayList<>(p.lots);
                all.addAll(p.taverns);all.addAll(p.inns);
                for(var s:p.district.sites)all.add(s.lot());
                var footprint=new HashMap<Plan.Point,Plan.Lot>();
                for(var l:all){
                    if(!p.paving.containsKey(l.point(0,-1)))throw new AssertionError("Missing landing "+l);
                    for(int u=-l.span();u<=l.span();u++)for(int v=0;v<=l.depth();v++){
                        var pt=l.point(u,v);var prev=footprint.put(pt,l);
                        if(prev!=null&&!(prev.joined()&&l.joined()&&Math.abs(u)==l.span()))
                            throw new AssertionError("Overlap "+l+" with "+prev+" at "+pt);
                    }
                }
                if(pubs>=2){
                    for(int i:new int[]{2,4,5})if(!p.lots.get(i).joined())throw new AssertionError("Missing shared frontage");
                    terraces+=1+p.arcade.size()/3;
                }
                if(layout>=16){
                    var copy=new Plan(plain,seed,-64,layout,size);
                    if(!p.district.sites.equals(copy.district.sites)||!p.taverns.equals(copy.taverns)
                        ||!p.district.gates.equals(copy.district.gates)||!p.paving.equals(copy.paving))
                        throw new AssertionError("Reload changed the district "+size+" "+seed);
                    var styles=new HashSet<Integer>();
                    var areas=new HashSet<Integer>();
                    for(var l:p.taverns){
                        if(!styles.add(p.pub(l)))throw new AssertionError("Repeated tavern design "+l);
                        themes.add(p.pub(l));
                        areas.add((l.span()*2+1)*(l.depth()+1));
                        for(int v:p.boards(l))if(v>=l.depth()||Math.abs(p.board(l,v))>=l.span())
                            throw new AssertionError("Game outside premises "+l);
                    }
                    if(areas.size()!=pubs)throw new AssertionError("Repeated pub size "+size+" "+seed);
                    for(var s:p.district.sites)if(s.use()==District.Use.STORE)
                        storeSizes.add((2*s.lot().span()+1)+"x"+(s.lot().depth()+1));
                    var homes=p.district.sites.stream().filter(s->s.use()==District.Use.PLOT).toList();
                    long edge=homes.stream().filter(s->Math.max(Math.abs(s.lot().x()),Math.abs(s.lot().z()))>p.radius*.54).count();
                    if(edge<p.district.initialPlots())throw new AssertionError("Few edge homes "+size+" "+seed);
                    if(p.district.sites.stream().noneMatch(s->s.use()==District.Use.TOWNHOUSE))
                        throw new AssertionError("Missing neighbours "+size+" "+seed);
                    for(var g:p.district.gates)for(int u=-4;u<=4;u++)for(int v=-2;v<=2;v++){
                        var pt=new Plan.Point(g.dx()*(p.wall()+v)+g.dz()*(g.shift()+u),
                            g.dz()*(p.wall()+v)-g.dx()*(g.shift()+u));
                        if(footprint.containsKey(pt))throw new AssertionError("Gate encroachment "+pt);
                    }
                }else if(size==District.Size.CITY&&p.district.sites.stream().filter(s->s.use()==District.Use.PLOT&&
                    Math.max(Math.abs(s.lot().x()),Math.abs(s.lot().z()))>p.wall()).count()<8)
                    throw new AssertionError("Missing neighbourhood");
                samples++;
            }
        }
        if(storeSizes.size()<3)throw new AssertionError("Insufficient shop variety "+storeSizes);
        System.out.println("Verified general store sizes "+storeSizes);
        if(themes.size()!=5)throw new AssertionError("Missing pub themes "+themes);
        System.out.println("Verified "+samples+" Superflat layouts, "+terraces+" retail rows, five tavern designs and outlying homes");
    }
    // All three footprints occur in a city. Five seeds cycle each footprint
    // through all themes, including the two generations of saved booths.
    private static void taprooms(){
        var size=District.Size.CITY;
        int d=2*size.radius/Plan.STEP+1;
        var flat=new int[d*d];
        Arrays.fill(flat,-61);
        var variants=new HashSet<Plan.Point>();
        for(int seed=0;seed<5;seed++){
            var current=new Plan(flat,seed,-64,Plan.CURRENT,size);
            for(int layout:new int[]{16,17,18,19,Plan.CURRENT}){
                var p=new Plan(flat,seed,-64,layout,size);
                if(!p.taverns.equals(current.taverns))throw new AssertionError("Moved tavern footprint "+seed);
                for(var lot:p.taverns){
                    int theme=p.pub(lot);
                    variants.add(new Plan.Point(lot.depth(),theme));
                    int[] rows=lot.depth()==14?(layout>=18&&theme==2?new int[]{3,4,6}:new int[]{3,6,9}):
                        layout>=17&&lot.depth()==11&&theme==0?new int[]{3,5}:new int[]{3,6};
                    if(layout>=19){
                        if(theme==3)rows=switch(lot.depth()){
                            case 8 -> new int[]{3,4,6};
                            case 11 -> new int[]{3,4,6,7};
                            default -> new int[]{3,4,6,7,9};
                        };
                        if(theme==4&&lot.depth()==11)rows=new int[]{3,6,7};
                        if(theme==4&&lot.depth()==14)rows=new int[]{3,4,6,7,9};
                    }
                    if(!Arrays.equals(p.boards(lot),rows))throw new AssertionError("Game rows "+layout+" "+lot);
                    int[] stools=lot.depth()==8?new int[]{3,5}:new int[]{3,5,7};
                    if(layout>=20&&theme==0)stools=switch(lot.depth()){
                        case 8 -> new int[]{2,4,6};
                        case 11 -> new int[]{2,4,6,8};
                        default -> new int[]{3,5,7,9};
                    };
                    if(!Arrays.equals(p.stools(lot),stools))throw new AssertionError("Bar stools "+layout+" "+lot);
                    for(int v:rows){
                        boolean booth=layout<18&&v==6&&lot.depth()>8&&(theme==1||theme==4);
                        if(p.board(lot,v)!=(booth?-4:-3))throw new AssertionError("Game booth "+layout+" "+lot);
                    }
                }
            }
        }
        if(variants.size()!=15)throw new AssertionError("Missing tavern layouts "+variants);
        System.out.println("Verified 15 tavern plans and saved board and stool locations from layouts 16 through 19");
    }
    public static void main(String[] args) {
        taprooms();
        if(Arrays.equals(args,new String[]{"taprooms"}))return;
        ages.update.UpdateCheck.run();
        newTowns();
        RulesCheck.run();
        landing();
        forests();
        terrain();
        streets();
        zoning();
        districts();
        int accepted = 0, taverns = 0, yards = 0, wings = 0, complete = 0;
        int[] counts=new int[Plan.BUILDINGS+1];
        for (int seed = 0; seed < 500; seed++) {
            var survey = new int[Plan.SIZE * Plan.SIZE];
            for (int i = 0; i < survey.length; i++) {
                int x = i % Plan.SIZE, z = i / Plan.SIZE;
                survey[i] = seed < 200 ? 78 : 78 + (int) (5 * Math.sin((seed + x) / 3.0) + 4 * Math.cos((seed + z) / 3.0));
            }
            var plan = new Plan(survey, seed, 63);
            var restored = new Plan(survey.clone(), seed, 63);
            if (!plan.lots.equals(restored.lots) || !plan.paving.equals(restored.paving))
                throw new AssertionError("Unstable survey " + seed);
            if (plan.lots.size() < 6) continue;
            accepted++;
            counts[Math.min(Plan.BUILDINGS,plan.lots.size())]++;
            var inn = plan.lots.get(0);
            boolean large = inn.span() >= 4 && inn.depth() >= 9;
            boolean yard = plan.lots.get(1).wing() != 0;
            boolean wing = plan.lots.get(3).wing() != 0;
            if (large) taverns++;
            if (yard) yards++;
            if (wing) wings++;
            if (large && yard && wing) complete++;
            var legacy = new Plan(survey.clone(), seed, 63, 2);
            var core = new Plan(survey.clone(), seed, 63, 4);
            if (legacy.lots.stream().anyMatch(l -> l.wing() != 0) || !legacy.paving.equals(core.paving)
                    || !plan.lots.subList(0,core.lots.size()).equals(core.lots)
                    || !plan.paving.entrySet().containsAll(core.paving.entrySet()))
                throw new AssertionError("Changed a saved layout " + seed);
            var queue = new ArrayDeque<Plan.Point>();
            var reached = new HashSet<Plan.Point>();
            queue.add(new Plan.Point(0, 0));
            while (!queue.isEmpty()) {
                var a = queue.remove();
                if (!reached.add(a)) continue;
                for (var b : List.of(new Plan.Point(a.x()+1, a.z()), new Plan.Point(a.x()-1, a.z()),
                        new Plan.Point(a.x(), a.z()+1), new Plan.Point(a.x(), a.z()-1))) {
                    if (plan.paving.containsKey(b) && Math.abs(plan.paving.get(a) - plan.paving.get(b)) <= 1)
                        queue.add(b);
                }
            }
            var footprints = new HashSet<Plan.Point>();
            for (var lot : plan.lots) {
                if (!reached.contains(lot.point(0, -1))) throw new AssertionError("Disconnected lot " + seed);
                if (lot.wing() != 0) {
                    int start = lot.wingStart(lot.equals(plan.lots.get(1)));
                    for (int v = start-1; v <= start+5; v++)
                        for (int u = lot.span()+2; u <= Math.abs(lot.outer())+1; u++) {
                            var p = lot.point(Integer.signum(lot.wing())*u, v);
                            if (plan.paving.containsKey(p) || !plan.clearance.contains(p) ||
                                Math.max(Math.abs(p.x()), Math.abs(p.z())) > Plan.R || !footprints.add(p))
                                throw new AssertionError("Unsafe extension " + seed);
                        }
                }
                for (int u = -lot.span()-1; u <= lot.span()+1; u++) {
                    for (int v = -2; v <= lot.depth()+1; v++) {
                        var point = lot.point(u, v);
                        if (Math.max(Math.abs(point.x()), Math.abs(point.z())) > Plan.R || !footprints.add(point))
                            throw new AssertionError("Clipped or overlapping lot " + seed);
                    }
                }
            }
        }
        System.out.println("Taverns " + taverns + ", yards " + yards + ", wings " + wings + ", all three " + complete);
        System.out.println("Lot counts (14+ grouped) "+Arrays.toString(counts));
        if(counts[Plan.BUILDINGS]<100)throw new AssertionError("Too few full sets of buildings");
        if (complete < 100) throw new AssertionError("Too few complete market towns");
        if (accepted == 0 || !new Plan(new int[Plan.SIZE * Plan.SIZE], 0, 63).lots.isEmpty())
            throw new AssertionError("Invalid site selection");
        System.out.println("Checked 500 surveys, including " + accepted + " complete town plans");
    }
}
