import java.util.List;
import java.util.Map;

/** Single-block inn kitchen fittings. The cook looks into the north face of each model. */
final class KitchenCatalog {
    private KitchenCatalog(){}
    private static final String OAK=MedievalCatalog.O, SPRUCE=MedievalCatalog.W, DARK=MedievalCatalog.D,
        TIMBER=MedievalCatalog.FLOOR, BRASS="@aged_brass", COPPER=MedievalCatalog.C,
        IRON=MedievalCatalog.K, STEEL="@pewter", IVORY="quartz_block_top", BLUE="blue_wool";
    private static final List<String> FOOD=List.of("bread","cheese","smoked_meat","cooked_beef",
        "cooked_porkchop","baked_potato","cooked_cod");

    static void variants(String name,String base,Map<String,String> models){
        switch(name){
            case "kitchen_serving_counter","back_plate_counter","back_plate_corner","plate_counter"->{
                for(int i=0;i<=6;i++)models.put(",plates="+i,i==6?base:base+"_"+i);
            }
            case "stone_hearth_oven"->{
                models.put(",lit=false,prep=empty",base);
                models.put(",lit=true,prep=empty",base+"_bread");
                for(String food:FOOD){
                    models.put(",lit=false,prep="+food,base);
                    models.put(",lit=true,prep="+food,base+"_"+food);
                }
            }
            case "copper_pan_rack"->{
                models.put(",pan=true",base);
                models.put(",pan=false",base+"_away");
            }
            case "kitchen_prep_counter"->{
                models.put(",prep=empty",base);
                for(String food:FOOD)models.put(",prep="+food,base+"_"+food);
            }
        }
    }
    static void generate(){
        servingCounter();
        plateCabinet(false);
        plateCabinet(true);
        MedievalCatalog.counter("plate_counter",SPRUCE,DARK,COPPER,false);
        MedievalCatalog.finish();
        MedievalCatalog.locale.put("block.crafttheages.back_plate_counter","Back Bar Counter · Plates");
        MedievalCatalog.locale.put("block.crafttheages.back_plate_corner","Back Bar Counter · Plates · Inside Corner");
        MedievalCatalog.locale.put("block.crafttheages.plate_counter","Bar Counter · Plates");
        oven();
        ovenHood();
        rack();
        prepCounter();
        MedievalCatalog.finish();
        heldPan();
    }
    private static void box(String material,double x,double y,double z,double X,double Y,double Z){
        MedievalCatalog.b(material,x,y,z,X,Y,Z);
    }
    private static void save(String suffix){
        MedievalCatalog.snapshot(MedievalCatalog.name+"_"+suffix,"");
    }
    // Match the 2-unit plinth, copper bands and full-depth oak top of the
    // dry cabinet. The serving counter is reversed in a mixed run.
    private static void frame(boolean pass,boolean corner){
        box(DARK,0,0,1,16,2,pass?15:16);
        box(SPRUCE,1,2,13,15,14,pass?14:16);
        if(pass){
            box(DARK,2,2.5,14,14,13.5,14.625);
            MedievalCatalog.motif(BLUE,"inn_counter_cloth","south",2.5,2.625,14.625,13.5,12.875,14.875);
            for(double x:new double[]{2.25,13})for(double y:new double[]{2.375,12.375})
                box(BRASS,x,y,14.875,x+.75,y+.75,15.25);
        }
        for(int x:new int[]{0,15}){
            if(x==0&&corner)box(SPRUCE,x,2,13,1,14,16);
            else box(SPRUCE,x,2,1,x+1,14,pass?15:16);
            for(int y:new int[]{3,12}){
                if(!corner||x==15)box(COPPER,x,y,.75,x+1,y+.65,1);
                if(pass)box(COPPER,x,y,15,x+1,y+.65,15.25);
            }
        }
        box(TIMBER,0,14,0,16,15,16);
        box(OAK,0,15,0,16,16,16);
    }
    private static void plateCabinet(boolean corner){
        MedievalCatalog.start(corner?"back_plate_corner":"back_plate_counter");
        frame(false,corner);
        shelf();
    }
    private static void servingCounter(){
        MedievalCatalog.start("kitchen_serving_counter");
        // The dining side repeats the crescent and gold stitching of the inn banner.
        MedievalCatalog.art("inn_counter_cloth",0x172f77,0xffbe37,
            "......++......","....++#....+..","...+##....+@+.",
            "...+##.....+..","...+##........",".+.+##.....+..",
            "....###...+#..","....+###+##...",".....o####....",
            "......ooo.....","..#........#..","....######....");
        frame(true,false);
        shelf();
    }
    private static void shelf(){
        box(DARK,1,7.5,1,15,8.5,13);
        plates(7,5.75);
    }
    static void plates(double z,double radius){
        for(int i=0;i<6;i++){
            save(Integer.toString(i));
            double y=(i<3?2:8.5)+1.625*(i%3);
            disk(STEEL,y,y+.25,z,radius-1.875);
            disk(IVORY,y+.25,y+.75,z,radius-.875);
            disk(IVORY,y+.75,y+1.125,z,radius-.125);
            disk(BLUE,y+1.125,y+1.5,z,radius);
            disk(IVORY,y+1.5,y+1.625,z,radius-.625);
        }
    }
    private static void disk(String material,double y,double top,double z,double r){
        box(material,8-r,y,z-r*.5,8+r,top,z+r*.5);
        box(material,8-r*.8125,y,z-r*.8125,8+r*.8125,top,z+r*.8125);
        box(material,8-r*.5,y,z-r,8+r*.5,top,z+r);
    }
    private static void oven(){
        MedievalCatalog.start("stone_hearth_oven");
        for(String food:FOOD){
            hearth();
            fire(true);
            // Copper skillet set across the grate, with the prepared dish on top.
            box(IRON,2.75,7,2,13.25,7.5,12.5);
            box(COPPER,2.875,7.5,2.25,13.125,8,12.375);
            box(IRON,7.25,7.5,.25,8.75,8.125,2.25);
            box(COPPER,3,8,2,13,8.375,2.5);
            ingredients(food,true);
            save(food);
            MedievalCatalog.mesh.clear();
            MedievalCatalog.textures.clear();
        }
        hearth();
        fire(false);
    }
    private static void fire(boolean cooking){
        var mesh=MedievalCatalog.mesh;
        String flame=MedievalCatalog.texture("campfire_fire");
        mesh.glow(MedievalCatalog.texture("magma"),3,3.125,2.375,13,4,11);
        mesh.glow(MedievalCatalog.texture("campfire_log_lit"),3.25,4,2.875,12.75,5.375,4.5);
        mesh.glow(flame,3,4,2.75,13,cooking?8:6.75,2.8125);
        mesh.glow(flame,3.5,4.75,8.25,12.5,cooking?14:8.5,8.3125);
    }
    private static void hearth(){
        String stone="stone_bricks",ash="polished_andesite";
        box(stone,0,0,1,16,2,16);
        box(ash,0,2,0,16,3,16);
        box("blackstone",2,3,12,14,16,16);
        box(IRON,2,3,2,14,3.125,12);
        box("blackstone",2,15.5,3,14,16,12);
        // Deep jambs run up to the spring of the arch. The hood continues
        // these courses above the seam without occupying the cook's aisle.
        for(int side:new int[]{-1,1}){
            double x=side<0?0:13.625;
            box(stone,x,3,2,x+2.375,16,16);
            for(int y=3;y<12;y+=3)
                box(y==6?"stone":ash,x+.0625,y+.0625,.625,x+2.3125,y+2.9375,2);
            x=side<0?0:13;
            box("smooth_stone",x,11.5,.25,x+3,12.5,12);
            x=side<0?0:12.625;
            box("andesite",x,12.5,.625,x+3.375,14.25,14);
            x=side<0?0:11.5;
            box(ash,x,14.25,.5,x+4.5,16,14);
        }
        // Ash drawer, wrought pull, charred logs and iron dogs.
        box(IRON,3,.25,.625,13,1.875,1);
        box(STEEL,6,.75,.25,10,1.375,.625);
        for(double x:new double[]{3.25,11.75}){
            box(IRON,x,3.125,1.5,x+1,4,12);
            box(IRON,x,4,1.5,x+1,6,2.5);
            box(BRASS,x,6,1.5,x+1,6.5,2.5);
        }
        box("coal_block",4,4,6,12,5.625,8);
    }
    private static void ovenHood(){
        MedievalCatalog.start("stone_oven_hood");
        String stone="stone_bricks",ash="polished_andesite";
        box(stone,0,0,3,16,5,16);
        box("blackstone",4.5,0,2.875,11.5,2,3);
        for(double x:new double[]{0,10.5})box("stone",x,0,.5,x+5.5,2,3);
        for(double x:new double[]{0,10})box(ash,x,2,.75,x+6,4.5,3);
        // Pale projecting keystone, stepped mantel and a copper-trimmed vent.
        box("smooth_stone",5.5,.75,.25,10.5,4.5,3);
        box(BRASS,7.25,1.75,.125,8.75,3.25,.25);
        box("andesite",0,4.5,0,16,5.5,16);
        box(ash,.5,5.5,.75,15.5,6.25,16);
        box(stone,1,6.25,2,15,10,16);
        box(COPPER,4.5,6.875,1.625,11.5,9.375,2);
        box(IRON,5,7.25,1.5,11,9,1.625);
        for(double x:new double[]{6,7.75,9.5})box(STEEL,x,7.25,1.375,x+.5,9,1.5);
        box("andesite",2,10,3.25,14,11,16);
        box(stone,2.5,11,4.5,13.5,13,16);
        box(ash,3,13,5.5,13,14,16);
        box(stone,3.5,14,6.5,12.5,16,16);
    }

    private static void rack(){
        MedievalCatalog.wall("copper_pan_rack");
        box(TIMBER,.5,12.5,14,15.5,15.5,16);
        box(DARK,0,15,13.75,16,16,16);
        for(double x:new double[]{1,14}){
            box(IRON,x,12,13.5,x+1,15.5,14);
            for(double y:new double[]{12.5,14.5})box(BRASS,x+.25,y,13.25,x+.75,y+.5,13.5);
        }
        for(double x:new double[]{4.75,12.25}){
            box(IRON,x-.375,13.75,11.125,x+.375,14.375,14);
            box(BRASS,x-.5,13.75,10.875,x+.5,14.75,11.375);
        }
        new Pan(12.25,7.75,12.5,.75,false).draw();
        save("away");
        new Pan(4.75,5.625,12.5,1,false).draw();
    }

    /** The copper base faces out on the rack. In hand, the bowl opens upwards. */
    private record Pan(double x,double y,double z,double scale,boolean held){
        void part(String mat,double u,double v,double w,double U,double V,double W){
            if(held)box(mat,x+scale*u,y-scale*W,z+scale*v,x+scale*U,y-scale*w,z+scale*V);
            else box(mat,x+scale*u,y+scale*v,z-scale*W,x+scale*U,y+scale*V,z-scale*w);
        }
        void draw(){
            // Seven courses taper to a rounded foot. The rolled lip catches the
            // light around a dark, seasoned iron lining.
            for(int i=-3;i<=3;i++){
                double edge=4-Math.abs(i)*.75;
                double lo=i==0?-1.75:i<0?-1.75+i*.75:1+(i*.75);
                double hi=i==0?1.75:lo+.75;
                part(COPPER,-edge,lo,.5,edge,hi,1);
                part(IRON,-edge+.5,lo,.25,edge-.5,hi,.5);
                for(double u:new double[]{-edge,edge-.5}){
                    part(COPPER,u,lo,-1,u+.5,hi,.5);
                    part(BRASS,u,lo,-1.25,u+.5,hi,-1);
                }
                if(Math.abs(i)==3){
                    part(COPPER,-edge+.5,lo,-1,edge-.5,hi,.5);
                    part(BRASS,-edge+.5,lo,-1.25,edge-.5,hi,-1);
                }
            }
            // Raised copper foot with a narrow burnished ring on the underside.
            for(boolean inset:new boolean[]{false,true}){
                String metal=inset?COPPER:BRASS;
                double r=inset?2.375:2.75,w=inset?1.375:1.25;
                part(metal,-r,-1.5,1,r,1.5,w);
                part(metal,-1.5,-r,1,1.5,r,w);
            }
            part(IRON,-.625,4,-.625,.625,9.125,.5);
            part(DARK,-.75,5,-.75,.75,8,.625);
            for(double v:new double[]{4.5,7.75,9})part(BRASS,-.875,v,-.875,.875,v+.375,.75);
            for(double v:new double[]{5.5,6.875})part(COPPER,-.25,v,-.875,.25,v+.375,.75);
        }
    }
    private static void heldPan(){
        MedievalCatalog.mesh.clear();
        var textures=MedievalCatalog.textures;
        textures.clear();
        MedievalCatalog.extent=new double[]{48,48,48,-16,-16,-16};
        new Pan(8,8,5.25,1.125,true).draw();
        textures.put("particle","minecraft:block/copper_block");
        String display="""
            "display":{
              "gui":{"rotation":[55,218,0],"translation":[0,-0.5,0],"scale":[1.1,1.1,1.1]},
              "thirdperson_righthand":{"rotation":[75,0,0],"translation":[0,4.25,-1],"scale":[0.83,0.83,0.83]},
              "thirdperson_lefthand":{"rotation":[75,0,0],"translation":[0,4.25,-1],"scale":[0.83,0.83,0.83]},
              "firstperson_righthand":{"rotation":[15,25,0],"translation":[-1,3,-2],"scale":[0.75,0.75,0.75]},
              "firstperson_lefthand":{"rotation":[15,25,0],"translation":[-1,3,-2],"scale":[0.75,0.75,0.75]},
              "ground":{"translation":[0,1,0],"scale":[0.5,0.5,0.5]},
              "fixed":{"rotation":[-90,0,0]}
            }
            """;
        MedievalCatalog.write(MedievalCatalog.ROOT+"models/item/copper_pan.json",
            "{\"parent\":\"minecraft:block/block\","+display+",\"textures\":"+MedievalCatalog.dictionary(textures)
            +",\"elements\":["+String.join(",",MedievalCatalog.mesh.elements("copper_pan"))+"]}");
        MedievalCatalog.write(MedievalCatalog.ROOT+"items/copper_pan.json",
            "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"crafttheages:item/copper_pan\"}}");
        MedievalCatalog.locale.put("item.crafttheages.copper_pan","Copper Pan");
    }

    private static void prepCounter(){
        MedievalCatalog.start("kitchen_prep_counter");
        for(String food:FOOD){
            bench();
            ingredients(food,false);
            save(food);
            MedievalCatalog.mesh.clear();
            MedievalCatalog.textures.clear();
        }
        bench();
    }
    private static void onBoard(String material,double x,double y,double z,double X,double Y,double Z){
        box(material,x,y+2,z,X,Y+2,Z);
    }
    private static void bench(){
        frame(false,false);
        box(SPRUCE,1,2,2,15,14,13);
        for(double x:new double[]{1.25,8.25}){
            box(DARK,x,2,1,x+6.5,8.5,2);
            box(TIMBER,x+.625,2.625,.875,x+5.875,7.875,1);
            double hinge=x<8?x:x+4.5;
            for(double y:new double[]{2.75,7})box(IRON,hinge,y,.6875,hinge+2,y+.625,1);
            double pull=x<8?x+5:x+.625;
            box(BRASS,pull,5,.25,pull+.875,6.25,.875);
        }
        box(TIMBER,1.25,8.875,1,14.75,11.625,2);
        box(IRON,6,9.375,.75,10,11,1);
        box(BRASS,6.5,9.875,.375,9.5,10.5,.75);
        // A striped linen draped over the drawer front.
        box("white_wool",2,5.5,.25,5.25,11.875,.625);
        box("white_wool",2,11.625,.25,5.25,12,2);
        for(double y:new double[]{6,6.75})box(BLUE,2,y,.125,5.25,y+.375,.25);
        // A thick end-grain board with two dark breadboard ends.
        onBoard(TIMBER,1,14,1.75,15,14.375,13.5);
        onBoard("stripped_birch_log",1.375,14.375,2.125,14.625,14.75,13.125);
        for(double x:new double[]{2,13.5})onBoard(TIMBER,x,14.375,2.125,x+.5,14.75,13.125);
        // Forged blade, honed edge, brass bolster and two rivets.
        onBoard(STEEL,4,14.75,3,9.25,15,5.125);
        onBoard(STEEL,3.25,14.75,3.75,4,15,5.125);
        onBoard(STEEL,2.75,14.75,4.5,3.25,15,5.125);
        onBoard("iron_block",4,14.75,3,9.25,15.0625,3.5);
        onBoard(BRASS,9.25,14.75,3.375,9.875,16,5.25);
        onBoard(DARK,9.875,14.75,3.75,13,15.75,5);
        for(double x:new double[]{10.25,12.125})onBoard(BRASS,x,15.75,4.125,x+.375,15.875,4.5);
    }
    private static void garnish(boolean baking,String material,double x,double y,double z,double X,double Y,double Z){
        // The prep board sits above a full-height worktop. The pan is lower inside the arch.
        double offset=baking?-6.75:2;
        box(material,x,y+offset,z,X,Y+offset,Z);
    }
    private static void ingredients(String food,boolean baking){
        String fat="sandstone_top",red="red_concrete",pink="pink_terracotta";
        switch(food){
            case "bread"->{
                garnish(baking,fat,3.5,14.75,7,10,15.375,11);
                garnish(baking,"yellow_terracotta",4,15.375,7.375,9.5,15.875,10.625);
                for(int x:new int[]{5,7,9})garnish(baking,fat,x,15.875,8,x+.375,16,10);
            }
            case "cheese"->{
                for(int i=0;i<6;i++)garnish(baking,"yellow_wool",4+i,14.75,6.5+i*.375,5+i,15.875,11.5-i*.375);
                garnish(baking,"orange_terracotta",3.5,14.75,6.5,4,16,11.5);
                for(int x:new int[]{5,7})garnish(baking,"yellow_terracotta",x,15.875,x+2.75,x+.75,16,x+3.5);
            }
            case "smoked_meat"->{
                for(double z:new double[]{6.5,8.5,10.5}){
                    garnish(baking,"brown_terracotta",4,14.75,z,10,15.5,z+1.5);
                    garnish(baking,"red_terracotta",4.25,15.5,z+.125,9.75,15.875,z+1.375);
                    garnish(baking,fat,4.25,15.875,z+.25,8.5,16,z+.625);
                }
            }
            case "cooked_beef"->{
                garnish(baking,red,3.5,14.75,7,7.5,15.875,11);
                garnish(baking,red,4.25,14.75,6.25,6.75,15.875,11.75);
                garnish(baking,fat,3.5,15.875,7,4.25,16,11);
                for(double x:new double[]{8,9.5}){
                    garnish(baking,red,x,14.75,7,x+1,15.875,11);
                    garnish(baking,fat,x,15.875,7,x+1,16,7.625);
                }
            }
            case "cooked_porkchop"->{
                garnish(baking,pink,4,14.75,7,8.5,15.875,11);
                garnish(baking,pink,5,14.75,6.25,7.5,15.875,11.75);
                garnish(baking,fat,4,15.875,7,4.75,16,11);
                garnish(baking,IVORY,8.5,14.75,8,11.5,15.5,9);
                garnish(baking,IVORY,11,14.75,7.5,12,15.75,9.5);
            }
            case "baked_potato"->{
                for(double x:new double[]{3.5,7.5}){
                    garnish(baking,"yellow_terracotta",x,14.75,7.5,x+3.25,15.75,10.5);
                    garnish(baking,fat,x+.5,15.75,8,x+2.75,16,10);
                }
            }
            case "cooked_cod"->{
                garnish(baking,STEEL,3,14.75,7,4,15.375,11);
                garnish(baking,STEEL,4,14.75,8,5.25,15.375,10);
                garnish(baking,"light_blue_terracotta",5.25,14.75,7,11,15.75,11);
                garnish(baking,IVORY,5.25,15.75,7,11,15.875,8);
                garnish(baking,IRON,9.75,15.75,9.5,10.375,16,10.125);
                for(double x:new double[]{6.25,7.5})garnish(baking,STEEL,x,15.75,8,x+.5,15.875,10.5);
            }
            default->throw new IllegalArgumentException(food);
        }
        // Fresh herbs beside the cut ingredients.
        garnish(baking,"green_wool",11,14.75,10.5,13,15.125,11.125);
        garnish(baking,"lime_wool",11.5,14.75,11.125,12.125,15.375,12.25);
        garnish(baking,"green_wool",12.25,14.75,9.625,13,15.375,10.5);
    }
}
