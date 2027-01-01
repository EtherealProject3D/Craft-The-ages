import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Builds the six Creative plates from one definition of each model.
 * Units are sixteenths of a block; a north-facing facade is at z=0.
 * Ordinary materials are atlas references, so changing packs also changes the architecture.
 */
public final class MedievalCatalog {
    static final String O="oak_planks", W="spruce_planks", D="dark_oak_planks", B="stripped_dark_oak_log",
        L="stripped_oak_log", S="stone_bricks", P="polished_andesite", G="gold_block", C="copper_block",
        I="deepslate_tiles", K="polished_blackstone", F="iron_block", A="red_wool", H="yellow_wool",
        N="blue_wool", E="green_wool", T="white_wool", V="orange_wool", R="bricks", M="mangrove_planks",
        FLOOR="stripped_spruce_log", GLASS="light_blue_stained_glass", FLAME="shroomlight", LEAF="green_terracotta";
    static final String[] FACES={"down","up","west","east","north","south"};
    static final String NS="crafttheages:";
    static final String ROOT="assets/crafttheages/";
    static Path output;
    static final StringBuilder rows=new StringBuilder();
    static final Set<String> unique=new LinkedHashSet<>();
    static final Map<String,String> locale=new TreeMap<>();
    static final Map<String,String> textures=new LinkedHashMap<>();
    static final CatalogMesh mesh=new CatalogMesh();
    static int plate,parts;
    static String name,kind;
    static double[] extent;
    static void write(String path,String contents){
        try{
            var file=output.resolve(path);
            Files.createDirectories(file.getParent());
            Files.writeString(file,contents+"\n");
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static String quoted(String text){return "\""+text+"\"";}
    static String dictionary(Map<String,String> map){
        StringJoiner obj=new StringJoiner(",","{","}");
        map.forEach((key,value)->obj.add(quoted(key)+":"+quoted(value)));
        return obj.toString();
    }
    static String number(double v){return v==(int)v?String.valueOf((int)v):Double.toString(v);}
    static String coord(double... values){
        var out=new StringJoiner(",","[","]");
        for(double v:values)out.add(number(v));
        return out.toString();
    }
    static void start(String id){start(id,"floor");}
    static void wall(String id){start(id,"wall");}
    static void ornament(String id){start(id,"ornament");}
    static void start(String id,String type){
        finish();
        if(!unique.add(id))throw new IllegalArgumentException(id);
        name=id;kind=type;
        textures.clear();mesh.clear();
        extent=new double[]{48,48,48,-16,-16,-16};
    }
    // Save the current mesh without finalising the block, so every variant shares its joinery.
    static void snapshot(String id,String display){
        var materials=new LinkedHashMap<>(textures);
        materials.put("particle",textures.values().iterator().next());
        write(ROOT+"models/block/"+id+".json","{\"parent\":\"minecraft:block/block\","+display+
            "\"textures\":"+dictionary(materials)+",\"elements\":["+String.join(",",mesh.elements(id))+"]}");
    }
    static final Map<String,String> VESSELS=Map.of(
        "bar_counter","empty_tankard","back_bar_counter","empty_tankard",
        "glass_counter","empty_glass","back_glass_counter","empty_glass",
        "goblet_counter","empty_goblet","back_goblet_counter","empty_goblet");
    static String vesselLoot(){
        String vessel=VESSELS.get(name);
        var counts=new StringJoiner(",");
        for(int i=0;i<=4;i++)counts.add("{\"type\":\"minecraft:set_count\",\"count\":"+i+
            ",\"condition\":{\"type\":\"minecraft:match_block\",\"blocks\":\"crafttheages:"+name+"\",\"state\":{\"mugs\":\""+i+"\"}}}");
        return ",{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"crafttheages:"+vessel+"\",\"modifier\":["+counts+"]}]}";
    }
    static void finish(){
        if(name==null)return;
        var elements=mesh.elements(name);
        if(elements.isEmpty())throw new IllegalStateException("Missing model for "+name);
        String base=NS+"block/"+name;
        boolean bed=name.equals("oak_bed");
        var models=new LinkedHashMap<String,String>();
        switch(name){
            case "oak_bed"->{for(String part:List.of("head","foot"))models.put(",part="+part,base+"_"+part);}
            case "serving_tray"->{
                models.put(",tray=loaded",base);
                models.put(",tray=empty",base+"_empty");
                models.put(",tray=away",base+"_away");
            }
            case "kitchen_serving_counter","back_plate_counter","back_plate_corner","plate_counter","stone_hearth_oven","copper_pan_rack","kitchen_prep_counter"->
                KitchenCatalog.variants(name,base,models);
            default->{
                if(VESSELS.containsKey(name))for(int i=0;i<=4;i++)models.put(",mugs="+i,i==4?base:base+"_"+i);
                else models.put("",base);
            }
        }
        var states=new StringJoiner(",");
        int y=0;
        for(String side:List.of("north","east","south","west")){
            for(var model:models.entrySet())
                states.add(quoted("facing="+side+model.getKey())+":{\"model\":"+quoted(model.getValue())+",\"y\":"+y+"}");
            y+=90;
        }
        write(ROOT+"blockstates/"+name+".json","{\"variants\":{"+states+"}}");
        textures.put("particle",textures.values().iterator().next());
        double size=Math.max(12,Math.max(extent[4]-extent[1],Math.max(extent[3]-extent[0],extent[5]-extent[2])));
        double scale=Math.round(1000*10/size)/1000.0;
        double up=Math.round((8-(extent[4]+extent[1])/2)*scale*10)/10.0;
        int yaw=(VESSELS.containsKey(name)||name.equals("plate_counter"))&&!name.startsWith("back_")?29:name.endsWith("_sign")||name.startsWith("guild_")&&extent[2]<0?253:209;
        String gui="\"display\":{\"gui\":{\"rotation\":[25,"+yaw+",0],\"translation\":[0,"+up+",0],\"scale\":"+coord(scale,scale,scale)+"}}";
        write(ROOT+"models/block/"+name+".json","{\"parent\":\"minecraft:block/block\","+gui+
            ",\"textures\":"+dictionary(textures)+",\"elements\":["+String.join(",",elements)+"]}");
        String held=name.equals("serving_tray")?base+"_empty":base;
        write(ROOT+"items/"+name+".json","{\"model\":{\"type\":\"minecraft:model\",\"model\":"+quoted(held)+"}}");
        // Breaking the foot also removes the head, which owns the only drop.
        String condition=bed?",\"condition\":{\"type\":\"minecraft:match_block\",\"blocks\":"+quoted(NS+name)+
            ",\"state\":{\"part\":\"head\"}}":"";
        write("data/crafttheages/loot_table/blocks/"+name+".json",
            "{\"type\":\"minecraft:block\",\"modifier\":{\"type\":\"minecraft:explosion_decay\"},"+
            "\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":"+quoted(NS+name)+condition+"}]}"+
            (VESSELS.containsKey(name)?vesselLoot():"")+"]}");
        rows.append(name).append('\t').append(plate).append('\t').append(kind);
        for(double v:extent)rows.append('\t').append(number(v));
        rows.append('\n');
        var title=new StringJoiner(" ");
        for(var part:name.split("_"))title.add(Character.toUpperCase(part.charAt(0))+part.substring(1));
        locale.put("block.crafttheages."+name,title.toString());
        parts+=elements.size();
        name=null;
    }
    static String texture(String material){
        String key=material.startsWith("@")?material.substring(1):material;
        textures.putIfAbsent(key,(material.startsWith("@")?NS:"minecraft:")+"block/"+key);
        return quoted("#"+key);
    }
    static void b(String material,double x,double y,double z,double X,double Y,double Z){
        block(material,null,null,null,x,y,z,X,Y,Z);
    }
    static void motif(String material,String overlay,String sides,double x,double y,double z,double X,double Y,double Z){
        block(material,"@"+overlay,sides,null,x,y,z,X,Y,Z);
    }
    static void slant(String material,String axis,double degrees,double pivotY,double x,double y,double z,double X,double Y,double Z){
        block(material,null,null,new CatalogMesh.Turn(axis,degrees,pivotY),x,y,z,X,Y,Z);
    }
    static void block(String material,String overlay,String sides,CatalogMesh.Turn rotation,double x,double y,double z,double X,double Y,double Z){
        if(!(x<X&&y<Y&&z<Z&&x>=-16&&y>=-16&&z>=-16&&X<=32&&Y<=32&&Z<=32))
            throw new IllegalArgumentException(name+" "+coord(x,y,z,X,Y,Z));
        extent[0]=Math.min(extent[0],x);extent[1]=Math.min(extent[1],y);extent[2]=Math.min(extent[2],z);
        extent[3]=Math.max(extent[3],X);extent[4]=Math.max(extent[4],Y);extent[5]=Math.max(extent[5],Z);
        mesh.add(texture(material),overlay==null?null:texture(overlay),sides,rotation,
            new double[]{x,y,z},new double[]{X,Y,Z});
    }

    // Our house and guild emblems. Small, hand-authored pixel charts are shaded at 64 px.
    static void art(String key,int dark,int bright,String... map){
        var img=new BufferedImage(64,64,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<64;y++)for(int x=0;x<64;x++){
            int col=x/4,row=y/4;
            int value=dark;
            int i=row-(16-map.length)/2;
            if(i>=0&&i<map.length){
                String line=map[i];int j=col-(16-line.length())/2;
                if(j>=0&&j<line.length())value=switch(line.charAt(j)){
                    case '#'->bright;case '+'->0xffefb8;case '*'->0x613119;case 'o'->0xd58c38;
                    case '@'->0xfff5dc;case ':'->0xab5151;case 'x'->0x34221c;case 'g'->0x9ecc52;default->dark;
                };
            }
            if((col==0||col==15||row==0||row==15)&&!key.startsWith("cloth_"))value=0xde9f42;
            int shading=(x*13+y*11+x*y*9)%13-6+(x%4==0?5:0)-(y%4==3?5:0);
            int rgb=0;
            for(int shift:new int[]{0,8,16})rgb|=Math.clamp(((value>>shift)&255)+shading,0,255)<<shift;
            img.setRGB(x,y,rgb);
        }
        try{
            File png=output.resolve(ROOT+"textures/block/"+key+".png").toFile();
            Files.createDirectories(png.toPath().getParent());
            ImageIO.write(img,"png",png);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static void emblems(){
        art("baker",0x552711,0xf7bf41,"......oooo.","....o##+++o","..o##+o###o",".o##+o####o","o##+o###oo.","o+o###oo...","o###oo.....",".ooo.......");
        art("anvil",0x183052,0xc6d3df,".......+++#.","############",".##########.","..#########.","....#####...",".....###....","....#####...","...#######..","..#########.");
        art("tankard",0x781f21,0xf9a052,"++++++##...","o#####oo...","o+####oo##.","o+####oo.o#","o+####oo.o#","o+####oo.o#","o+####oo##.","o+####oo...","o#####oo...","o######o...");
        art("oak",0x841f20,0xf4b743,"....#....","...###...",".#.###.#.",".#######.","..#####..","....#....","##..#..##","#########",".#######.","..#####..","....#....","....#....");
        art("heron",0x15396c,0xe8e9dc,"....####....","...###x##oo.","...##.......","....##......",".....##.....","...####.....","..######....",".######.....","#######.....","..####......","...o.o......","...o.o......","...oo.oo....");
        art("wheat",0xa44917,0xf8c44f,"....#....",".#.###.#.",".#.###.#.",".#######.","..#####..","....#....",".#..#..#.",".#######.","..#####..","....#....","....#....","....#....");
        art("cask_grapes",0x391842,0xd0a0ef,
            ".....oo.....","......ogggg.","...gggo.gg..",".ggg..o.....",
            ".+#..+#..+#.","###.###.###.","##..##..##..","..+#..+#....",
            ".###.###....",".##..##.....","....+#......","...###......","...##.......");
        art("cask_apple",0x194532,0xf44a37,
            ".....o...gg.",".....o.gggg.","......ogg...","..###.o###..",
            ".##########.","##++########","#+##########","#+##########",
            "###########:",".#########:.","..#######:..","...##..#:...");
        art("pillow",0x644122,0xfce2a6,"#..........","#.+++......","#.+++####..","###########","###########","#.........#","#.........#");
        art("room_rug",0x192d64,0xe6ad40,"#............#",".#..........#.","..............","..............","..............","......##......",".....#..#.....",".....#..#.....","......##......","..............","..............","..............",".#..........#.","#............#");
        art("checkers",0xe1b17b,0x85332b,"##..##..##..##..","##..##..##..##..","..##..##..##..##","..##..##..##..##","##..##..##..##..","##..##..##..##..","..##..##..##..##","..##..##..##..##","##..##..##..##..","##..##..##..##..","..##..##..##..##","..##..##..##..##","##..##..##..##..","##..##..##..##..","..##..##..##..##","..##..##..##..##");
    }

    static void tile(String material){b(material,0,0,0,16,16,16);}
    static void frame(String timber,String core,boolean cross,boolean diagonal){
        b(core,0,0,.5,16,16,15.5);
        for(int z:new int[]{0,15}){
            for(int i:new int[]{0,14}){
                b(timber,i,0,z,i+2,16,z+1);
                b(timber,2,i,z,14,i+2,z+1);
            }
            if(diagonal){
                // Keep a slight setback at joints so the two timbers never share a face.
                slant(timber,"z",-45,8,7,0,z+.125,9,16,z+.875);
                if(cross)slant(timber,"z",45,8,7,0,z+.25,9,16,z+.75);
            }else for(int x:new int[]{5,10})b(timber,x,2,z,x+1,14,z+1);
        }
    }
    static void strut(String wood,double x,double X){
        b(wood,x,0,13,X,16,16);b(wood,x,13,0,X,16,13);
        // Low end attaches to the wall (+Z), high end bears on the cantilever.
        for(int i=1;i<13;i++)b(wood,x,13-i,i,X,Math.min(13,16-i),i+1);
        for(int i:new int[]{3,12})b(I,x-.125,i,12,X+.125,i+1,13);
    }
    static void beams(){
        start("oak_post"); b(S,2,0,2,14,2,14);b(P,3,2,3,13,3,13);
        b("stripped_oak_log",4,3,4,12,16,12);
        start("crossbeam");b(B,1,8,3,15,16,13);
        for(int x:new int[]{0,15})b("dark_oak_log_top",x,8,3,x+1,16,13);
        wall("knee_brace");strut(B,5,11);
        wall("corbel");b(W,1,12,0,15,16,16);b(D,2,9,1,14,12,16);b(W,4,6,5,12,9,16);
        b(B,5,1,10,11,6,16);b("spruce_log_top",4,10,.75,12,12,1);
        start("lime_plaster");tile("calcite");
        start("braced_panel");frame(B,"calcite",false,true);
        start("crossed_panel");frame(B,"white_terracotta",true,true);
        start("ochre_panel");frame(B,"yellow_terracotta",false,false);
        start("fieldstone");
        b("tuff",0,0,.5,16,16,16);
        // Unequal courses, with fine recessed mortar on the street side.
        int[][] joints={{0,6,16},{0,10,16},{0,4,11,16}};
        String[] stone={"andesite","stone","polished_andesite","andesite","stone","andesite","stone"};
        for(int i=0,j=0;i<joints.length;i++){
            int[] row=joints[i];
            for(int k=1;k<row.length;k++){
                b(stone[j++],row[k-1]+.15,i*5+.2,0,row[k]-.15,i==2?15.8:i*5+4.8,.5);
            }
        }
        start("stone_plinth");b(P,0,0,0,16,3,16);b(S,1,3,1,15,12,15);
        b("andesite",.5,12,.5,15.5,13,15.5);b(P,0,13,0,16,16,16);
        start("window_surround");b(P,0,0,0,16,2,16);b(S,1,2,3,4,13,13);
        b(S,12,2,3,15,13,13);b(P,0,13,2,16,16,14);b("smooth_stone",6,12,1,10,16,15);
        start("stone_arch");
        for(int x:new int[]{0,13}){
            b(S,x,0,3,x+3,8,13);
            b(P,x==0?0:12,8,2,x==0?4:16,10,14);
            b(S,x==0?1:11,10,3,x==0?5:15,13,13);
        }
        b(S,3,13,3,13,16,13);b(P,6,12,2,10,16,14);
        finish();
    }
    static void canopy(String id,String cloth,boolean corner){
        wall(id);
        if(!corner){
            for(int i=0;i<4;i++){
                int x=i*4;
                String m=i%2==0?cloth:T;
                slant(m,"x",-22.5,11,x,10,0,x+4,12,16);
                // Inset the two end hems where they meet the inclined canvas.
                double start=i==0?.125:x,end=i==3?15.875:x+4;
                b(m,start,5,0,end,9,1.5);
                b(m,x+.5,4,0,x+3.5,5,1.5);
                b(m,start,14,15,end,15,16);
            }
            return;
        }
        for(int z=0;z<8;z++)for(int x=0;x<8;x++){
            int step=Math.min(z,x);
            String m=(Math.max(x,z)/2)%2==0?cloth:T;
            b(m,x*2,(z==0||x==0)?4:7+step,z*2,x*2+2,9+step,z*2+2);
        }
    }
    static void hooks(){
        b(I,6,5,15,10,16,16);b(K,7,13,0,9,15,15);
        for(int z:new int[]{2,12})b(K,7.5,10,z,8.5,13,z+1);
        b(I,7,11,9,9,13,12);b(I,7,9,12,9,11,15);
    }
    static void sign(String id,String badge){
        wall(id);hooks();
        motif(D,badge,"east west",6.8,0,1,9.2,11,14);
    }

    // Projecting shop boards use separate painted trade marks and lettering.
    // The block entity draws the name on the two x faces of the lower rail.
    static void guild(String trade,String badge,int style){
        wall("guild_"+trade);
        String trim=style==2?G:style==1?O:C;
        String wood=style==1?FLOOR:style==2?B:W;
        // Forged arm, wall plate, stepped brace and turned finial.
        b(I,5.5,12,15,10.5,22,16);
        b(K,7,19,-5,9,20.5,15);
        for(int i=0;i<5;i++)b(I,7.25,14+i,14-i,8.75,15.75+i,15-i);
        for(int y:new int[]{13,21})b(trim,7.5,y,14.5,8.5,y+.75,15);
        b(I,6.5,18.5,-6,9.5,21,-4.5);
        b(trim,7,21,-5.75,9,22,-4.75);
        // Small hooded lamp below the finial, just clear of the painted crest.
        b(K,7.625,17.25,-5.375,8.375,18.5,-4.625);
        b(trim,7,16.5,-6,9,17.25,-4);
        b(I,6.375,16,-6.625,9.625,16.5,-3.375);
        b(FLAME,6.75,13.5,-6.25,9.25,16,-3.75);
        for(double x:new double[]{6.5,9.125})for(double z:new double[]{-6.5,-3.875})
            b(K,x,13.5,z,x+.375,16,z+.375);
        b(I,6.375,13,-6.625,9.625,13.5,-3.375);
        b(trim,7.5,12.5,-5.5,8.5,13,-4.5);
        for(int z:new int[]{-2,11}){
            b(K,7.5,16,z,8.5,19,z+1);
            b(trim,7.25,17.25,z-.25,8.75,18,z+1.25);
        }
        // Cross-rail carrying either a barrel-shaped, gabled or inset crest.
        b(wood,6.75,15.5,-3,9.25,16.5,13);
        b(wood,6.8,6,-1,9.2,15.5,11);
        for(int z:new int[]{-3,11}){
            int start=style==0?7:style==1?6:9;
            int top=style==0?14:style==1?12:15;
            b(wood,7,start,z,9,top,z+2);
            b(trim,6.75,start+1,z+.5,9.25,start+2,z+1.5);
        }
        motif(wood,badge,"east west",6.25,6.5,.5,9.75,15.5,9.5);
        // Leave a clear 17 × 6 area centred at (x = 6.4 / 9.6, y = 3.25, z = 5).
        b(D,6.4,.25,-4,9.6,6.25,14);
        for(double y:new double[]{0,6.25})b(trim,6.25,y,-4,9.75,y+.25,14);
        for(double z:new double[]{-4.5,14}){
            b(wood,6.25,.5,z,9.75,6,z+.5);
            for(int y:new int[]{1,5})b(trim,6,y,z,10,y+.5,z+.5);
        }
    }
    static void plaque(String id,String face,String frame,boolean post){
        if(post){
            start("guild_waypost");
            b(B,6,0,8,10,16,12);b(S,5,0,7,11,2,13);
            b(FLOOR,5,15,7,11,16,13);
        }else wall("guild_"+id);
        int y=post?10:8,z=post?6:14;
        b(W,0,y-5,z,16,y+5,z+2);
        b(face,1,y-4,z-.5,15,y+4,z);
        for(int i:new int[]{0,15}){
            b(frame,i,y-4,z-.75,i+1,y+4,z);
            for(int h:new int[]{y-3,y+2})b(I,i+.25,h,z-1,i+.75,h+.5,z-.75);
        }
        for(int h:new int[]{y-5,y+4})b(frame,0,h,z-.75,16,h+1,z);
    }
    static void guildSigns(){
        GuildEmblems.paint();
        guild("innkeeper","pillow",2);
        guild("smith","anvil",0);
        guild("grocer","apple",1);
        guild("weaver","spool",1);
        guild("florist","rose",0);
        guild("baker","baker",1);
        guild("butcher","boar",0);
        guild("clerk","scroll",2);
        guild("sexton","bell",2);
        guild("miller","windmill",1);
        guild("farmer","wheat",1);
        guild("guard","shield",0);
        guild("herder","ram",1);
        guild("groom","horseshoe",1);
        guild("store","coffer",0);
        guild("carpenter","saw",1);
        guild("tannery","hide",0);
        guild("tailor","shears",2);
        guild("apothecary","mortar",2);
        guild("jeweler","gem",2);
        guild("bookshop","book",0);
        guild("warehouse","coffer",1);
        guild("coop","hen",1);
        guild("granary","wheat",0);
        guild("brewery","kettle",0);
        guild("fishery","fish",1);
        guild("watermill","wheel",1);
        guild("sawmill","saw",0);
        guild("court","scales",2);
        guild("bounty","scroll",0);
        guild("treasury","crown",2);
        guild("barracks","shield",2);
        guild("library","book",2);
        guild("farmstead","oak",1);
        guild("tavern","tankard",0);
        plaque("plaque",D,C,false);
        plaque("brass",G,D,false);
        plaque("parchment","sandstone_top",B,false);
        plaque("waypost",D,O,true);
    }
    static void banner(String id,String badge,String body,boolean forked){
        banner(id,badge,body,H,forked?new int[]{0,1,2,2,1,0}:new int[]{2,1,0,0,1,2});
    }
    static void banner(String id,String badge,String body,String trim,int... hem){
        wall(id);
        b(D,1,14,13,15,16,15);b(G,0,13.8,12.8,1,16,15.2);b(G,15,13.8,12.8,16,16,15.2);
        motif(body,badge,"north south",2,3,13,14,14,14);
        for(int i=0;i<6;i++){
            int x=2+i*2,low=hem[i];
            b(body,x,low+.5,13,x+2,3,14);
            b(trim,x,low,13,x+2,low+.5,14);
        }
    }
    static void flowers(double x,double y,double z,String color){
        b(E,x-.5,y,z-.5,x+.5,y+4,z+.5);
        b("lime_terracotta",x-1.25,y+1,z-1,x+.25,y+2,z+.5);
        b(color,x-1.25,y+3,z-1.25,x+1.25,y+5.4,z+1.25);
        b(H,x-.7,y+5,z-.7,x+.7,y+5.8,z+.7);
    }
    static void signs(){
        canopy("striped_awning",V,false);
        canopy("awning_corner",E,true);
        wall("scalloped_trim");b(M,0,11,13,16,16,15);
        for(int i=0;i<16;i++){
            int drop=(int)Math.abs(i%8-3.5);
            b(A,i,6+drop,13,i+1,11,15);b(H,i,5+drop,13,i+1,6+drop,15);
        }
        for(int i:new int[]{3,11})b(G,i,3,13,i+2,5,15);
        wall("oak_bracket");strut(FLOOR,6,10);
        wall("sign_bracket");hooks();
        sign("bakery_sign","baker");sign("smithy_sign","anvil");sign("tavern_sign","tankard");
        banner("town_banner","oak",M,false);banner("forked_banner","heron",N,true);
        wall("shop_shutters");
        for(int x:new int[]{0,8}){
            for(int p=0;p<3;p++)b(p==1?"green_terracotta":"green_wool",x+2.5*p,0,14,x+2.5*p+2.5,16,16);
            for(int y:new int[]{2,12}){b(K,x,y,13,x+7.5,y+1.25,14);b(C,x+1,y,12.8,x+2,y+1,13);}
        }
        wall("flower_box");b(W,0,0,9,16,5,16);b(O,0,4,8,16,6,16);b("dirt",.5,6,9,15.5,6.2,15.5);
        for(int x:new int[]{2,5,8,11,14})flowers(x,6.2,x%2==0?11:13,x%2==0?A:T);
        finish();
    }

    // A north-facing elbow meets straight runs on its west and north edges.
    // Turn each layer at its own setback so both joints have the same profile.
    static void counterLayer(String material,double y,double top,double inset,boolean corner){
        b(material,0,y,inset,16,top,16);
        if(corner)b(material,inset,y,0,16,top,inset);
    }
    static void counter(String id,String wood,String inlay,String trim,boolean corner){
        start(id);
        counterLayer(D,0,2,3,corner);
        // At an inside corner the two end posts meet without an inset panel.
        double post=2.5;
        boolean shelves=VESSELS.containsKey(id)||id.equals("plate_counter");
        if(shelves){
            // Keep the public panel and rail. Open the south side towards the keeper.
            b(wood,0,2,4,16,14,6);
            for(int x:new int[]{0,15})b(wood,x,2,6,x+1,14,16);
            b(D,1,7.5,6,15,8.5,16);
        }else counterLayer(wood,2,14,corner?post:4,corner);
        if(!corner){
            b(inlay,2,3,3,14,13,4);
            for(int x:new int[]{0,14})b(wood,x,2,post,x+2,14,4);
            for(int y:new int[]{3,12})b(trim,2,y,2.8,14,y+.65,3);
        }
        counterLayer(FLOOR,14,15,2,corner);
        counterLayer(O,15,16,1,corner);
        if(shelves||id.startsWith("bar_")){
            // The adjoining rails already have brackets next to the bend.
            b(C,0,2,0,corner?1:16,3,1);
            if(!corner)for(int x:new int[]{2,13})b(K,x,1.5,1,x+1,2.5,4);
        }
        if(id.equals("plate_counter"))KitchenCatalog.plates(11,4.875);
        else if(shelves)stockShelves(id,12.75);
        if(id.equals("sales_counter"))for(int x=0;x<4;x++)for(int z=0;z<5;z++){
            String mat=(x+z)%2==0?V:T;
            b(mat,4+x*2,16,1+z*2,6+x*2,16.2,3+z*2);
            if(z<2)b(mat,4+x*2,14-z*2,.75,6+x*2,16-z*2,1);
        }
    }
    static void stockShelves(String id,double z){
        for(int i=0;i<4;i++){
            snapshot(id+"_"+i,"");
            double x=i%2==0?4.75:11.25,y=i<2?2:8.5;
            switch(VESSELS.get(id)){
                case "empty_glass"->GlassCatalog.glass(x,y,z,.88,null);
                case "empty_goblet"->goblet(x,y,z,.8,false);
                case "empty_tankard"->tankard(x-.75,y,z,.88,null);
                default->throw new IllegalArgumentException(id);
            }
        }
    }
    // Against a wall the work side faces the placer. The plinth and oak slab
    // run through to the wall so the sink and shelves can be joined in either order.
    static void backBar(String id){
        start(id);
        boolean corner=id.equals("back_bar_corner");
        counterLayer(D,0,2,1,corner);
        if(corner){
            // Meet the two end posts around the inside bend. Only the copper
            // bands turn the corner. The oak worktop spans the entire block.
            counterLayer(W,2,14,1,true);
            for(int y:new int[]{3,12}){
                b(C,0,y,.75,1,y+.65,1);
                b(C,.75,y,0,1,y+.65,.75);
            }
        }else for(int x:new int[]{0,15}){
            b(W,x,2,1,x+1,14,16);
            for(int y:new int[]{3,12})b(C,x,y,.75,x+1,y+.65,1);
        }
        boolean basin=id.equals("bar_basin");
        boolean shelves=VESSELS.containsKey(id);
        if(shelves){
            b(W,1,2,14,15,14,16);
            b(D,1,7.5,1,15,8.5,14);
        }else if(!corner){
            // The dry cabinet and wash basin share the same panelled doors.
            b(W,1,2,2,15,14,16);
            for(double x:new double[]{1.25,8.25}){
                b(D,x,2.5,1.25,x+6.5,13.5,2);
                b(FLOOR,x+.7,3.25,1.125,x+5.8,12.75,1.25);
            }
            for(int x:new int[]{6,9})b("@aged_brass",x,8,.5,x+1,9.5,1.125);
        }
        if(basin){
            // A folded linen towel hangs from the left door.
            b(T,2,6,.375,5.25,13.5,1.125);
            b(T,2,13.5,.375,5.25,13.875,2);
            b(N,2,6.75,.25,5.25,7.25,.375);
            b(N,2,7.625,.25,5.25,7.875,.375);
            // Cut the opening through both layers. The copper lip is flush with
            // the adjoining worktops and the water sits below the rim.
            cupWall(FLOOR,8,14,8,15,8,6.25);
            cupWall(O,8,15,8,16,8,6.25);
            cupWall(C,8,14,8,15.625,6.25,5.25);
            cupWall("cut_copper",8,15.625,8,16,6.25,5.25);
            for(double x:new double[]{2.75,12.25})for(double z:new double[]{2.75,12.25})
                b(C,x,14,z,x+1,16,z+1);
            b("light_blue_concrete",2.75,14,2.75,13.25,14.75,13.25);
            b("packed_ice",4.5,14.75,5,7.5,14.8,5.5);
            b("packed_ice",7.5,14.75,5.5,8.5,14.8,6);
            b("packed_ice",9.25,14.75,10,11.5,14.8,10.5);
        }else{
            b(FLOOR,0,14,0,16,15,16);
            b(O,0,15,0,16,16,16);
            if(shelves)stockShelves(id,3.25);
        }
    }
    static void legs(String wood,int size,int start,int height){
        for(int x:new int[]{start,16-start-size})for(int z:new int[]{start,16-start-size})
            b(wood,x,0,z,x+size,height,z+size);
    }
    static void tankard(double x,double y,double z,double k){
        tankard(x,y,z,k,"honeycomb_block");
    }
    static void cupWall(String material,double x,double y,double z,double top,double outer,double inner){
        for(int side:new int[]{-1,1}){
            double lo=side<0?-outer:inner,hi=side<0?-inner:outer;
            b(material,x-outer,y,z+lo,x+outer,top,z+hi);
            b(material,x+lo,y,z-inner,x+hi,top,z+inner);
        }
    }
    // A stepped foot, a knopped stem and a rolled lip. The brass accents match the wine cask.
    static void goblet(double x,double y,double z,double k,boolean wine){
        String brass="@aged_brass";
        b(G,x-1.65*k,y,z-1.65*k,x+1.65*k,y+.35*k,z+1.65*k);
        b(brass,x-1.12*k,y+.35*k,z-1.12*k,x+1.12*k,y+.6*k,z+1.12*k);
        b(G,x-.42*k,y+.6*k,z-.42*k,x+.42*k,y+2.45*k,z+.42*k);
        b(brass,x-.7*k,y+1.35*k,z-.7*k,x+.7*k,y+1.8*k,z+.7*k);
        b(G,x-1.1*k,y+2.45*k,z-1.1*k,x+1.1*k,y+2.85*k,z+1.1*k);
        b(G,x-1.65*k,y+2.85*k,z-1.65*k,x+1.65*k,y+3.35*k,z+1.65*k);
        b(brass,x-2*k,y+3.35*k,z-2*k,x+2*k,y+3.7*k,z+2*k);
        cupWall(G,x,y+3.7*k,z,y+5.6*k,2*k,1.65*k);
        cupWall(brass,x,y+5.6*k,z,y+5.85*k,2*k,1.65*k);
        cupWall(G,x,y+5.85*k,z,y+6.25*k,2.25*k,1.65*k);
        if(wine){
            b("nether_wart_block",x-1.65*k,y+3.7*k,z-1.65*k,x+1.65*k,y+5.8*k,z+1.65*k);
            b(A,x-1.32*k,y+5.8*k,z-1.2*k,x-.9*k,y+5.86*k,z+.1*k);
            b(A,x-.9*k,y+5.8*k,z-1.2*k,x-.35*k,y+5.86*k,z-.8*k);
        }
    }
    static void tankard(double x,double y,double z,double k,String liquid){
        if(liquid==null){
            b("cut_copper",x-2.3*k,y,z-2.3*k,x+2.3*k,y+.65*k,z+2.3*k);
            b("brown_terracotta",x-1.6*k,y+.65*k,z-1.6*k,x+1.6*k,y+.7*k,z+1.6*k);
            cupWall(C,x,y+.65*k,z,y+5*k,2*k,1.6*k);
            cupWall("cut_copper",x,y+5*k,z,y+5.65*k,2.3*k,1.6*k);
        }else{
            b(C,x-2*k,y,z-2*k,x+2*k,y+5*k,z+2*k);
            for(int offset:new int[]{0,5})b("cut_copper",x-2.3*k,y+offset*k,z-2.3*k,x+2.3*k,y+(offset+.65)*k,z+2.3*k);
            b(liquid,x-1.75*k,y+5.65*k,z-1.75*k,x+1.75*k,y+5.7*k,z+1.75*k);
        }
        for(int offset:new int[]{1,4})b(C,x+2*k,y+offset*k,z-.5*k,x+4*k,y+(offset+.7)*k,z+.5*k);
        b(C,x+3.3*k,y+k,z-.5*k,x+4*k,y+4.65*k,z+.5*k);
    }
    // Local north is toward the pillow. Both halves meet at mattress height 9.
    static void bedHalf(boolean head){
        textures.clear();mesh.clear();
        extent=new double[]{48,48,48,-16,-16,-16};
        b(W,0,3,0,16,6,16);
        if(head){
            b(O,2,5,0,14,13,2);
            b(O,1,13,0,15,14,2);
            for(int x:new int[]{0,14}){
                b(O,x,0,0,x+2,14,2);
                b(G,x,14,0,x+2,15,2);
            }
            b(T,0,6,2,16,9,10);
            b(T,2,9,2,14,10,8);
            b(N,0,6,10,16,9,16);
            b(G,0,9,11,16,9.125,12);
        }else{
            for(int x:new int[]{0,13})b(O,x,0,13,x+3,3,16);
            b(N,0,6,0,16,9,16);
            b(G,0,9,12,16,9.125,13);
            b(G,0,9,14,16,9.125,14.5);
        }
        textures.put("particle","minecraft:block/oak_planks");
        String id=head?"oak_bed_head":"oak_bed_foot";
        write(ROOT+"models/block/"+id+".json","{\"parent\":\"minecraft:block/block\",\"textures\":"+
            dictionary(textures)+",\"elements\":["+String.join(",",mesh.elements(id))+"]}");
    }
    // Use the bar's actual tankard mesh for servings. Center the grip vertically
    // and tip the inventory view down far enough to show what is in each mug.
    static void serving(String id,String liquid){
        textures.clear();mesh.clear();
        extent=new double[]{48,48,48,-16,-16,-16};
        tankard(7,4.5,8,1.25,liquid);
        if(id.equals("ale")){
            b(T,4.7,11.62,5.7,9.3,12.15,10.3);
            b(T,5.25,12.15,6.5,8,12.55,9.75);
            b(T,7.5,11.6,5,8.8,12.1,6);
            b(T,7.6,10.3,5,8.45,11.6,5.35);
        }else if(liquid!=null){
            b(H,5.25,11.625,6.3,5.8,11.7,7.9);
            b(H,5.8,11.625,6.3,6.5,11.7,6.8);
        }
        textures.put("particle","minecraft:block/copper_block");
        servingModel(id);
    }
    static void servingModel(String id){
        String display="""
            "display":{
              "gui":{"rotation":[32,205,0],"scale":[1.33,1.33,1.33]},
              "firstperson_righthand":{"rotation":[14,-25,0],"translation":[0.35,3.9,-1.1],"scale":[0.79,0.79,0.79]},
              "firstperson_lefthand":{"rotation":[14,155,0],"translation":[0.35,3.9,-1.1],"scale":[0.79,0.79,0.79]},
              "thirdperson_righthand":{"rotation":[75,90,0],"translation":[0,3.3,0.6],"scale":[0.84,0.84,0.84]},
              "thirdperson_lefthand":{"rotation":[75,-90,0],"translation":[0,3.3,0.6],"scale":[0.84,0.84,0.84]},
              "ground":{"translation":[0,2,0],"scale":[0.55,0.55,0.55]}
            }
            """;
        write(ROOT+"models/item/"+id+".json","{\"parent\":\"minecraft:block/block\","+display+
            ",\"textures\":"+dictionary(textures)+",\"elements\":["+String.join(",",mesh.elements(id))+"]}");
    }
    static void bottle(double x,double y,double z,String color){
        b(color,x-1.15,y,z-1.15,x+1.15,y+2.75,z+1.15);
        b(color,x-.55,y+2.75,z-.55,x+.55,y+4,z+.55);
        b(O,x-.4,y+4,z-.4,x+.4,y+4.55,z+.4);
        b(T,x-.85,y+.9,z-1.2,x+.85,y+2,z-1.15);
    }
    static void candle(double x,double y,double z){
        b(T,x-.85,y,z-.85,x+.85,y+2.75,z+.85);
        b(FLAME,x-.45,y+2.75,z-.45,x+.45,y+3.85,z+.45);
        b(H,x-.25,y+3.85,z-.25,x+.25,y+4.5,z+.25);
    }
    static void tavern(){
        counter("bar_counter",W,D,C,false);counter("bar_corner",W,D,C,true);
        start("bar_stool");legs(D,2,3,7);
        for(int i:new int[]{4,11}){b(W,i,3,4,i+1,4,12);b(W,4,3,i,12,4,i+1);}
        b(W,2,7,2,14,9,14);b(M,2,9,2,14,10,14);b(A,2.5,10,2.5,13.5,11,13.5);
        start("tapped_cask");BeverageCatalog.cask("ale");
        wall("bottle_shelf");
        for(int i:new int[]{0,14})b(D,i,0,14,i+2,16,16);
        for(int y:new int[]{1,8}){
            b(W,0,y,10,16,y+1,15);b(D,0,y+1,10,16,y+1.55,10.5);
            for(int i=0;i<4;i++)bottle(2.5+i*3.5,y+1,12.5,new String[]{E,A,"cyan_wool",V}[(i+y)%4]);
        }
        ornament("copper_tankard");tankard(7,0,8,1.25);
        ornament("serving_tray");b(FLOOR,1,0,2,15,1,14);
        for(int i:new int[]{1,14})b(D,i,1,2,i+1,2,14);
        for(int i:new int[]{2,13})b(W,1,1,i,15,2,i+1);
        snapshot("serving_tray_empty","\"display\":{\"gui\":{\"rotation\":[32,205,0],\"translation\":[0,5,0],\"scale\":[0.8,0.8,0.8]}},");
        write(ROOT+"models/block/serving_tray_away.json","{\"textures\":{\"particle\":\"minecraft:block/spruce_planks\"},\"elements\":[]}");
        tankard(5,1,9,.9);tankard(10.5,1,10,.75);
        b("honeycomb_block",6,1,4,13,2,7);b("yellow_terracotta",6.5,2,4.5,12.5,2.4,6.5);
        ornament("iron_chandelier");
        b(K,7,8,7,9,16,9);
        for(int i=1;i<6;i++)for(int x:new int[]{1,-1})for(int z:new int[]{1,-1})
            b(I,7+i*x,8-i,7+i*z,9+i*x,9-i,9+i*z);
        for(int x:new int[]{1,13})for(int z:new int[]{1,13})candle(x+1,4,z+1);
        for(int i:new int[]{1,13}){
            b(K,i,2,1,i+2,4,15);b(K,3,2,i,13,4,i+2);
            candle(i+1,4,8);candle(8,4,i+1);
        }
        start("hearth");b(P,0,0,0,16,2,16);b(I,2,2,12,14,12,16);
        for(int i:new int[]{0,13})b(S,i,2,3,i+3,13,16);
        b(S,0,12,3,16,15,16);b(W,-.25,15,2,16.25,17,16);
        b(S,1,17,5,15,20,16);b(S,2,20,6,14,23,16);b(S,3,23,7,13,27,16);
        b(B,3,2,5,13,4,9);b("magma",3,3,6,13,5,12);
        for(int x=4;x<13;x+=2){b(FLAME,x-1,4,6,x+1,x==8?11:7+x%4,9);b(H,x-.65,3.8,5.75,x+.65,6+x%3,6);}
        for(int x=3;x<=13;x+=2)b(K,x-.3,2,3,x+.3,6,4);
        b(I,3,4,3,13,4.8,4.25);candle(2.5,17,3.5);candle(13.5,17,3.5);
        start("games_table");legs(D,2,1,12);b(W,0,11,0,16,14,16);
        motif(O,"checkers","up",1,14,1,15,14.4,15);
        for(int j:new int[]{0,1,3,4,5,7})for(int k:new int[]{0,1}){
            double x=1.25+j*1.75,z=1.25+((k*6+j%2)*1.75);
            b(k==0?T:A,x,14.4,z,x+1.2,14.95,z+1.2);
        }
        ornament("dice_tray");b(E,1,0,2,15,1,14);
        for(int i:new int[]{0,14})b(W,i,0,1,i+2,2,15);
        for(int i:new int[]{1,13})b(W,2,0,i,14,2,i+2);
        for(int x:new int[]{4,9}){
            int z=x==4?5:8;b(T,x,1,z,x+3,4,z+3);
            for(double k:new double[]{.5,2}){b(K,x+k,4,z+k,x+k+.5,4.05,z+k+.5);b(K,x+k,1+k,z-.05,x+k+.5,1.5+k,z);}
            if(x==9)b(K,x+1.2,4,z+1.2,x+1.8,4.05,z+1.8);
        }
        start("lute_stand");b(W,2,0,4,14,1.5,13);b(B,7,1.5,10,9,18,12);
        b(O,4,2,6,12,11,10);b(FLOOR,3,4,6,13,9,10);b(O,5,11,6,11,13,10);
        b(L,4,4,5,12,10,6);b(D,7,12,6,9,22,9);b(K,6.75,7,4.75,9.25,9.5,5);
        b(W,6,19,6,10,22,9);
        for(int i:new int[]{19,21})b(G,5,i,7,11,i+1,8);
        for(double x:new double[]{7.4,8.35})b(H,x,5,4.5,x+.25,20,4.8);
        finish();
    }


    static void homes(){
        counter("reception_desk",W,N,G,false);

        wall("key_rack");
        b(W,1,1,14,15,14,16);b(D,0,14,12,16,16,16);b(D,0,0,13,16,1,16);
        for(int i=0;i<6;i++){
            int x=4+4*(i%3),y=i<3?6:12;
            b(K,x-.5,y-.35,12,x+.5,y+.5,14);
            if(i==1)continue;
            b(G,x-.8,y-1,11.5,x+.8,y+.4,12);
            b(G,x-.25,y-3.5,11.5,x+.25,y-1,12);
            b(G,x+.25,y-3.25,11.5,x+1,y-2.5,12);
        }
        ornament("guest_ledger");
        b(M,1,0,3,12,.6,12);
        for(int x:new int[]{1,6}){
            b("sandstone_top",x+.8,.6,3.6,x+5.2,1.4,11.4);
            for(int i=0;i<4;i++)b(FLOOR,x+1.25,1.4,5+i*1.5,x+4.5-i*.3,1.45,5.25+i*1.5);
        }
        b(A,6.25,.7,2,6.75,1.5,7);
        b(K,12,0,10,15,2.75,13);b(G,12.5,2.75,10.5,14.5,3.25,12.5);
        for(int i=0;i<5;i++)b(T,13+i*.5,3+i,11,14+i*.5,4+i,12);
        b(T,13.5,5,11,14,7,12);

        wall("room_plaque");
        b(D,1,4,14,15,12,16);motif(W,"pillow","north",2,4.5,13.5,14,11.5,14);
        for(int x:new int[]{1,14})b(G,x,7.5,13.25,x+1,8.5,14);

        // Keep a compact view of the whole bed for the inventory icon.
        start("oak_bed");
        legs(O,2,1,4);b(W,1,4,1,15,6,15);
        b(T,2,6,2,14,8,14);b(N,1,6,1,15,9,10);
        b(G,1,9,2,15,9.25,3);b(T,3,8,10,13,10,14);b(O,2,5,14,14,13,16);
        b(O,1,13,14,15,14,16);
        for(int x:new int[]{0,14}){b(O,x,0,14,x+2,14,16);b(G,x,14,14,x+2,15,16);}

        start("bedside_table");
        legs(W,2,2,3);b(D,2,3,2,14,13,14);
        for(int y:new int[]{3,8}){
            b(O,3,y+.5,1.5,13,y+4.75,2);b(G,7,y+2,1,9,y+3,1.5);
        }
        b(W,1,13,1,15,15,15);
        start("washstand");
        legs(W,2,1,11);b(W,1,3,3,15,4,13);b(O,0,11,0,16,13,16);
        b("quartz_block_bottom",2,13,3,11,15,12);b("light_blue_concrete",3,15,4,10,15.1,11);
        for(int i:new int[]{2,10}){
            b(T,i,15,3,i+1,16,12);b(T,3,15,i+1,10,16,i+2);
        }
        b("terracotta",11.5,13,10,15,17,13.5);b(C,12.25,17,10.75,14.25,19,12.75);
        b("terracotta",11.75,19,10,14.75,19.75,13.25);
        b(T,4,4,4,12,6,12);b(N,4,6,4,12,7,12);

        start("luggage_chest");
        b(O,1,0,2,15,7,14);b(D,1,7,2,15,8,14);b(W,1,8,2,15,10,14);
        b(W,1,10,3.5,15,11,12.5);
        for(int x:new int[]{2,12}){
            b(I,x,0,1.75,x+2,10.25,14.25);b(I,x,10.25,3.25,x+2,11.25,12.75);
            for(int y:new int[]{1,8})b(G,x+.5,y,1.5,x+1.5,y+1,1.75);
        }
        b(G,6.5,5,1.25,9.5,9,2);b(D,7.5,6,1,8.5,7.5,1.25);

        start("armchair");
        legs(W,2,2,4);b(D,1,4,2,15,6,14);b(N,2,6,1,14,8,13);
        b(W,1,6,13,15,17,15);b(N,2,8,11,14,16,13);
        for(int x:new int[]{1,12}){
            b(W,x,6,2,x+3,10,13);b(O,x,10,1,x+3,11,13);
            b(G,x+1,7,1.5,x+2,8,2);
        }
        for(int x:new int[]{4,8,12})b("light_blue_wool",x-.4,12,10.75,x+.4,13,11);
        ornament("reading_lamp");
        b(C,5,0,5,11,1,11);b(G,6,1,6,10,2,10);b(C,7,2,7,9,7,9);
        b(G,4,7,4,12,8,12);b(FLAME,4.5,8,4.5,11.5,11,11.5);
        b("sandstone_top",5,11,5,11,12,11);b(G,6,12,6,10,13,10);
        start("blue_runner");
        motif(N,"room_rug","up",0,0,0,16,.6,16);
        start("room_divider");
        for(int x:new int[]{0,7,14}){
            b(W,x,0,7,x+2,24,9);b(G,x,24,7,x+2,25,9);b(W,x,0,5,x+2,2,11);
        }
        for(int x:new int[]{2,9}){
            b(N,x,3,7.5,x+5,23,8.5);
            for(int y:new int[]{3,9,22})b(O,x,y,7,x+5,y+1,9);
            motif(N,"wheat","north south",x,10,7.25,x+5,22,8.75);
        }
        finish();
    }

    static void shelving(String wood){
        for(int x:new int[]{0,14})b(wood,x,0,5,x+2,24,15);
        b(D,2,2,14,14,23,15);
        for(int y:new int[]{1,8,15,22})b(wood,2,y,4,14,y+1,14);
        b(O,0,23,3,16,25,16);
    }
    static void shops(){
        counter("sales_counter",W,O,D,false);
        counter("corner_counter",W,O,D,true);
        ornament("merchant_scales");
        b(W,4,0,5,12,1,11);b(C,6,1,6,10,2,10);b(G,7.25,2,7.25,8.75,14,8.75);
        b(G,2,11,7.5,14,12,8.5);b(C,7,10,7,9,13,9);
        for(int x:new int[]{3,13}){
            for(int offset:new int[]{-2,2})b(C,x-.25,5,8+offset-.2,x+.25,11,8+offset+.2);
            b(C,x-.25,11,6,x+.25,11.5,10);
            b(G,x-2.5,5,5.5,x+2.5,5.5,10.5);b(C,x-1.75,4,6.25,x+1.75,5,9.75);
        }
        b(G,2,5.5,7,4,6.5,9);b(F,12,5.5,7,14,7.5,9);

        ornament("coin_box");
        b(W,1,0,4,15,3,13);b(D,1,3,11,15,9,13);
        for(int x:new int[]{1,14})b(O,x,3,4,x+1,4,11);
        for(int z:new int[]{4,10})b(O,2,3,z,14,4,z+1);
        b(G,7,2,3.5,9,4,4);b(G,7,7,10.5,9,9,11);
        for(int i=0;i<3;i++){
            int x=3+4*i;
            for(int j=0;j<5-i;j++)b(List.of(C,F,G).get(i),x,3+j*.65,6,x+2.5,3.55+j*.65,9);
        }
        start("bread_rack");
        shelving(W);
        for(int y:new int[]{2,9,16})for(int x:new int[]{2,6,10}){
            String crust=y==9?"orange_terracotta":"yellow_terracotta";
            b(crust,x+.25,y,5,x+3.75,y+2,12);b(crust,x+.75,y+2,5.5,x+3.25,y+3,11.5);
            for(int z:new int[]{6,8,10})b("sandstone_top",x+.75,y+3,z,x+3,y+3.25,z+.5);
        }
        start("pastry_case");
        b(W,0,0,1,16,4,15);b(O,0,4,0,16,5,16);b("quartz_block_bottom",1,5,1,15,5.5,15);
        for(int x:new int[]{0,15})for(int z:new int[]{0,15})b(C,x,5,z,x+1,14,z+1);
        b(O,0,14,0,16,15,16);b(GLASS,1,5,.25,15,14,.75);
        for(int x:new int[]{2,9})for(int z:new int[]{2,9}){
            b("yellow_terracotta",x,5.5,z,x+5,7,z+5);
            b(x==z?T:"red_terracotta",x+.25,7,z+.25,x+4.75,8,z+4.75);
            for(int i:new int[]{1,3})b(x==z?A:"sandstone_top",x+i,8,z+1,x+i+1,8.5,z+4);
        }

        start("produce_stand");
        legs(W,2,1,6);
        for(int i=0;i<3;i++){
            int z=5*i,y=6+3*i;
            b(W,0,y,z,16,y+2,z+5);b(O,0,y+2,z,16,y+4,z+1);
            for(int x:new int[]{0,15})b(O,x,y+2,z+1,x+1,y+4,z+5);
            for(int j=0;j<4;j++){
                double x=1.25+3.5*j;
                b(List.of(A,V,LEAF).get(i),x,y+2,z+1.5,x+3,y+5,z+4.5);
                b(i==0?B:"lime_terracotta",x+1,y+5,z+2,x+(i==0?1.5:2.5),y+6,z+3);
            }
        }
        b(W,0,3,15,16,16,16);
        start("flour_sack");
        String canvas="sandstone_top";
        b(canvas,3,0,3,13,10,13);b(canvas,2,2,2,14,8,14);b(canvas,4,10,4,12,13,12);
        b(M,3.75,11,3.75,12.25,12,12.25);b(canvas,3,13,3,13,15,13);
        b(T,4,15,4,12,15.2,12);b(O,8,15.2,9,11,16,11);b(W,10,16,9,14,17,11);
        motif(canvas,"wheat","north",5,2.5,1.75,11,8,2);
        start("cloth_shelf");
        shelving(D);
        String[] colors={A,V,H,E,"cyan_wool",N,"purple_wool","pink_wool",T};
        for(int i=0;i<9;i++){
            int x=2+i%3*4,y=2+i/3*7;
            b(colors[i],x+.2,y,4.5,x+3.8,y+4,13.5);
            b(colors[i],x+.75,y+.75,4,x+3.25,y+3.25,4.5);
            b(O,x+1.35,y+1.35,3.75,x+2.65,y+2.65,4);
            b(H,x+.15,y,7,x+3.85,y+4.1,8);
        }
        wall("herb_rail");
        b(O,0,13,14,16,16,16);
        for(int i=0;i<4;i++){
            int x=2+4*i,d=i%2;
            b(K,x-.5,11,12,x+.5,15,14);
            b(E,x-.6,5+d,12,x+.6,12,13.5);b(C,x-1,9,11.75,x+1,10,13.75);
            b(LEAF,x-1.5,4+d,11,x+1.5,8+d,14);
            for(int j=-1;j<2;j++)b(i%2==0?"lime_terracotta":"purple_wool",x+j-.4,j==0?1+d:3+d,10.75,x+j+.4,6+d,12);
        }

        start("weapon_rack");
        b(D,0,0,3,16,2,14);
        for(int x:new int[]{0,14})b(W,x,2,9,x+2,22,12);
        for(int y:new int[]{3,15})b(O,0,y,7,16,y+2,9);
        for(int x:new int[]{3,8,13}){
            b(B,x-.65,15,5,x+.65,21,7);b(C,x-1,20,4.75,x+1,22,7.25);
            b(G,x-2.25,14,5,x+2.25,15,7);
            b(x==8?"light_gray_concrete":F,x-1,4,5,x+1,14,7);
            b(F,x-.5,2,5.5,x+.5,4,6.5);
            b(I,x-.5,15,6,x+.5,16,8);
        }
        start("armor_stand");
        b(P,1,0,3,15,2,13);b(W,6,2,6,10,26,10);
        b(O,1,16,6,15,19,10);
        b("light_gray_concrete",3,7,4,13,19,12);
        b(I,3,7,3.75,13,11,12.25);
        b(D,2.75,10,3.5,13.25,12,12.5);b(G,6.75,10,3.25,9.25,12,3.5);
        for(double x:new double[]{.5,11.5})b(F,x,15,3,x+4,20,13);
        b(F,4,21,4,12,27,12);b(F,5,27,5,11,28,11);
        b(K,4.25,22,3.75,11.75,24,4);b(F,7.5,21,3.5,8.5,25,3.75);
        b(A,7,28,7,9,30,12);b(M,7,25,12,9,29,14);
        finish();
    }

    static void lantern(int x,int y,int z){
        for(int i:new int[]{0,6})b(K,x-3,y+i,z-3,x+3,y+i+1,z+3);
        b(FLAME,x-2.25,y+1,z-2.25,x+2.25,y+6,z+2.25);
        for(int i:new int[]{-3,2})for(int j:new int[]{-3,2})b(I,x+i,y+1,z+j,x+i+1,y+6,z+j+1);
        b(C,x-2,y+7,z-2,x+2,y+8,z+2);b(I,x-1,y+8,z-1,x+1,y+10,z+1);
    }
    static void streets(){
        start("street_lamp");
        b(S,3,0,6,13,4,16);b(P,4,4,7,12,6,15);
        b(B,6,6,9,10,29,13);b(I,5,6,8,11,8,14);
        b(W,5,28,1,11,30,16);b(FLOOR,6,30,9,10,31,13);
        for(int i=0;i<3;i++)b(B,7,24+i*1.5,7-i*1.5,9,26+i*1.5,9-i*1.5);
        lantern(8,18,4);
        wall("wall_lantern");hooks();lantern(8,3,5);

        start("waypost");
        b(B,6,0,7,10,30,11);b(D,5,30,6,11,31,12);b(W,6,31,7,10,32,11);
        b(FLOOR,5,0,6,11,3,12);
        for(int i=0;i<3;i++){
            boolean left=i==1;
            int x=left?2:1,y=10+i*6;
            String wood=left?W:O;
            b(wood,x,y,5,x+13,y+5,7);
            b(wood,left?1:14,y+1,5,left?2:15,y+4,7);b(wood,left?0:15,y+2,5,left?1:16,y+3,7);
            b(K,7.5,y+2,4.5,8.5,y+3,5);
            b(List.of(A,E,N).get(i),left?3:11,y+.1,4.8,left?5:13,y+4.9,5);
        }

        start("notice_board");
        for(int x:new int[]{1,12})b(B,x,0,8,x+3,26,11);
        b(W,0,9,6,16,25,8);b(D,0,7,5.5,16,9,8.5);
        for(int i=0;i<3;i++){
            int x=1+i*5,y=i%2==1?11:16;
            b("sandstone_top",x,y,5.5,x+4,y+7,6);
            for(int j=0;j<3;j++)b(FLOOR,x+.5,y+3+j,5.25,x+3,y+3.25+j,5.5);
            b(K,x+1.75,y+6,5,x+2.25,y+6.5,5.5);
            b(M,x+2,y+.5,5,x+3.5,y+2,5.5);
        }
        for(int i=0;i<5;i++)b(M,0,24+i,1+i*2,16,26+i,3+i*2);

        start("village_well");
        b(S,1,0,1,15,5,15);b("light_blue_concrete",2,5,2,14,7,14);
        for(int p:new int[]{0,13}){
            b(S,p,4,3,p+3,9,13);b(S,0,4,p,16,9,p+3);
            b(P,p,9,3,p+3,10,13);b(P,0,9,p,16,10,p+3);
        }
        for(int x:new int[]{0,13})b(B,x,10,6,x+3,23,10);
        b(W,3,18,7,13,20,9);b("yellow_terracotta",7,12,7.5,8,18,8.5);
        b(W,5,9,5.5,10,13,11);b(I,4.75,12,5.25,10.25,13,11.25);
        for(int i=0;i<4;i++){
            b(M,0,21+i*2,i*2,16,24+i*2,2+i*2);
            b(M,0,21+i*2,14-i*2,16,24+i*2,16-i*2);
        }
        b(D,0,30,7,16,31,9);

        start("stone_trough");
        b(S,1,0,4,15,4,12);b("light_blue_concrete",1,4,4,15,7,12);
        for(int z:new int[]{2,12})b(P,0,2,z,16,8,z+2);
        for(int x:new int[]{0,14})b(P,x,2,4,x+2,8,12);
        start("street_bench");
        for(int x:new int[]{1,13}){
            for(int z:new int[]{4,10})b(I,x,0,z,x+2,6,z+2);
            b(K,x,5,3,x+2,6,13);b(I,x,6,12,x+2,15,14);
        }
        for(int z:new int[]{3,6,9})b(O,0,6,z,16,8,z+2.75);
        for(int y:new int[]{9,12}){
            b(W,0,y,11,16,y+2.75,12);
            for(int x:new int[]{1,14})b(K,x,y+1,10.75,x+1,y+2,11);
        }
        start("tree_planter");
        b(S,2,0,2,14,6,14);b(P,1,6,1,15,8,15);b("dirt",2,8,2,14,8.5,14);
        b(FLOOR,6.5,8.5,6.5,9.5,21,9.5);
        for(int x:new int[]{4,9,12})flowers(x,8.5,x==9?12:4,x==12?T:A);
        b(LEAF,4,15,4,12,17,12);b(E,2,17,2,14,23,14);
        b(LEAF,3,23,3,13,25,13);b("lime_terracotta",5,25,5,11,27,11);
        for(int i:new int[]{1,14}){
            b(LEAF,i,18,4,i+1,22,12);
            b(LEAF,4,18,i,12,22,i+1);
        }

        start("handcart");
        b(W,3,5,5,13,7,16);b(K,1,4,9,15,5,11);
        for(int x:new int[]{3,11}){b(B,x,4,0,x+2,5,10);b(K,x,0,4,x+2,4,5);}
        for(int y:new int[]{7,10}){
            for(int x:new int[]{3,12})b(O,x,y,5,x+1,y+2.5,16);
            b(O,4,y,15,12,y+2.5,16);
        }
        for(int x:new int[]{0,14}){
            b(C,x,3.5,9,x+2,5.5,11);
            for(int i:new int[]{0,8}){
                b(D,x,i,7,x+2,i+1,13);b(D,x,2,5.5+i,x+2,7,6.5+i);
            }
            for(double y:new double[]{1,6.75})for(double z:new double[]{6,12.75})b(D,x,y,z,x+2,y+1.25,z+1.25);
            b(L,x+.5,1,9.5,x+1.5,8,10.5);b(L,x+.5,4,6.5,x+1.5,5,13.5);
        }
        start("rain_barrel");
        b(W,2,0,2,14,13,14);b(O,1,3,2,15,11,14);b(O,2,3,1,14,11,15);
        for(int y:new int[]{1,11})b(I,1.5,y,1.5,14.5,y+1,14.5);
        for(int i:new int[]{2,13}){b(O,i,13,2,i+1,15,14);b(O,3,13,i,13,15,i+1);}
        b("light_blue_concrete",3,13,3,13,14,13);
        start("firewood_stack");
        b(D,0,0,2,16,1,14);
        for(int y=0;y<3;y++)for(int i=0;i<4-y;i++){
            int x=y*2+i*4,h=1+y*4,z=1+(y+i)%2;
            b("spruce_log",x,h,z,x+4,h+4,15);b("spruce_log_top",x+.5,h+.5,z-.5,x+3.5,h+3.5,z);
            b("spruce_log_top",x+.5,h+.5,15,x+3.5,h+3.5,15.5);
        }
        start("drain_grate");
        b(K,0,0,0,16,13,16);
        for(int i:new int[]{0,14}){
            b(P,i,13,0,i+2,16,16);b(P,2,13,i,14,16,i+2);
        }
        for(int i=2;i<14;i+=2)b(I,i,14,2,i+1,16,14);
        b(F,2,13,7,14,14,9);
        finish();
    }


    static void labels(){
        String[] keys={"timber","signs","tavern","homes","shops","streets","forestry","agriculture",
            "kitchen","metallurgy","tools","armory","commerce","transport","primitive"};
        String[] names={"Timber & Masonry","Awnings & Signs","Tavern Furnishings","Inns & Homes",
            "Shop Fittings","Streets & Lighting","Forestry","Agriculture","Food & Drink","Metallurgy",
            "Tools & Equipment","Weapons & Armor","Commerce","Transportation","Primitive Survival"};
        for(int i=0;i<keys.length;i++)locale.put("tab.crafttheages."+keys[i],"CTA - "+names[i]);
    }
    public static void main(String[] args){
        output=Path.of(args[0]);
        emblems();
        labels();
        plate=0;beams();
        plate=1;signs();
        plate=2;tavern();
        plate=3;homes();
        plate=4;shops();
        plate=5;streets();
        if(unique.size()!=72)throw new IllegalStateException("Expected six sets of twelve catalog blocks");
        plate=1;
        canopy("red_awning",A,false);
        canopy("green_awning",E,false);
        canopy("blue_awning",N,false);
        banner("heron_banner","heron",N,false);
        banner("kettle_banner","tankard",M,false);
        banner("wheat_banner","wheat",V,false);
        guildSigns();
        finish();
        TavernBanners.generate();
        // Extra variants follow the fixed six-by-twelve showroom catalogue.
        plate=2;
        for(String id:List.of("wine","cider","mead","water","milk","apple_juice","grape_juice","berry_juice","lemonade")){
            start(id+"_cask");
            BeverageCatalog.cask(id);
        }
        BeverageCatalog.dispensers();
        counter("glass_counter",W,D,C,false);
        start("bar_outside_corner");GlassCatalog.outsideCorner();
        counter("goblet_counter",W,D,C,false);
        backBar("bar_basin");
        backBar("back_bar_counter");
        backBar("back_glass_counter");
        backBar("back_goblet_counter");
        backBar("back_bar_cabinet");
        backBar("back_bar_corner");
        finish();
        locale.put("block.crafttheages.bar_counter","Bar Counter · Tankards");
        locale.put("block.crafttheages.glass_counter","Bar Counter · Glasses");
        locale.put("block.crafttheages.goblet_counter","Bar Counter · Gold Goblets");
        locale.put("block.crafttheages.bar_basin","Bar Wash Basin");
        locale.put("block.crafttheages.back_bar_cabinet","Back Bar Cabinet");
        locale.put("block.crafttheages.back_bar_corner","Back Bar Cabinet · Inside Corner");
        locale.put("block.crafttheages.back_bar_counter","Back Bar Counter · Tankards");
        locale.put("block.crafttheages.back_glass_counter","Back Bar Counter · Glasses");
        locale.put("block.crafttheages.back_goblet_counter","Back Bar Counter · Gold Goblets");
        locale.put("block.crafttheages.bar_corner","Bar Counter · Inside Corner");
        locale.put("block.crafttheages.bar_outside_corner","Bar Counter · Outside Corner");
        locale.put("block.crafttheages.tapped_cask","Ale Cask");
        bedHalf(true);
        bedHalf(false);
        plate=8;
        KitchenCatalog.generate();
        for(String type:List.of("block","item"))
            write("data/minecraft/tags/"+type+"/beds.json","{\"values\":[\"crafttheages:oak_bed\"]}");
        serving("ale",T);
        serving("cider","honeycomb_block");
        serving("mead","gold_block");
        for(String id:List.of("empty_goblet","wine")){
            textures.clear();mesh.clear();
            extent=new double[]{48,48,48,-16,-16,-16};
            goblet(8,4,8,1.28,id.equals("wine"));
            textures.put("particle","minecraft:block/gold_block");
            servingModel(id);
        }
        write(ROOT+"items/empty_goblet.json","{\"model\":{\"type\":\"minecraft:model\",\"model\":\"crafttheages:item/empty_goblet\"}}");
        locale.put("item.crafttheages.empty_goblet","Empty Gold Goblet");
        GlassCatalog.items();
        PlateCatalog.items();
        serving("empty_tankard",null);
        write(ROOT+"items/empty_tankard.json","{\"model\":{\"type\":\"minecraft:model\",\"model\":\"crafttheages:item/empty_tankard\"}}");
        locale.put("item.crafttheages.empty_tankard","Empty Copper Tankard");
        DiscCatalog.generate();
        write("ages-decor.tsv",rows.toString().stripTrailing());
        write("assets/ages_catalog/lang/en_us.json",dictionary(locale));
        System.out.println("Craft the Ages: "+unique.size()+" block models, "+parts+" elements");
    }
}
