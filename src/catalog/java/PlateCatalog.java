/** Menu items and table displays share the same plate. In the display's default
 * transform the foot rests exactly on the local origin, at model height 8. */
final class PlateCatalog {
    private PlateCatalog(){}
    private static final String IVORY="quartz_block_top", METAL="@pewter", GOLD="@aged_brass",
        BLUE="blue_terracotta", BUTTER="yellow_wool", CRUMB="sandstone_top",
        TOAST="yellow_terracotta", CHAR="brown_terracotta", CRUST="orange_terracotta",
        HERB="lime_wool", LEAF="green_wool", BROWN="red_terracotta", FAT="birch_planks";
    private static final double TOP=8.875;
    private static final String DISPLAY="""
        "display":{
          "gui":{"rotation":[45,205,0],"translation":[0,-0.75,0],"scale":[1.02,1.02,1.02]},
          "firstperson_righthand":{"rotation":[16,-20,0],"translation":[0.25,3.1,-1.25],"scale":[0.72,0.72,0.72]},
          "firstperson_lefthand":{"rotation":[16,160,0],"translation":[0.25,3.1,-1.25],"scale":[0.72,0.72,0.72]},
          "thirdperson_righthand":{"rotation":[75,90,0],"translation":[0,2.9,0.5],"scale":[0.73,0.73,0.73]},
          "thirdperson_lefthand":{"rotation":[75,-90,0],"translation":[0,2.9,0.5],"scale":[0.73,0.73,0.73]},
          "ground":{"translation":[0,1.5,0],"scale":[0.54,0.54,0.54]},
          "fixed":{"rotation":[90,0,0],"scale":[0.9,0.9,0.9]}
        }
        """;

    static void items(){
        item("empty_plate","Empty Plate",()->{});
        item("plated_bread","Plated Bread",PlateCatalog::bread);
        item("plated_cheese","Plated Cheese",PlateCatalog::cheese);
        item("plated_smoked_meat","Plated Smoked Meat",PlateCatalog::smoked);
        item("plated_cooked_beef","Plated Steak",PlateCatalog::steak);
        item("plated_cooked_porkchop","Plated Porkchop",PlateCatalog::chop);
        item("plated_baked_potato","Plated Baked Potato",PlateCatalog::potato);
        item("plated_cooked_cod","Plated Cod",PlateCatalog::cod);
    }

    private static void item(String id,String label,Runnable meal){
        MedievalCatalog.textures.clear();
        MedievalCatalog.mesh.clear();
        MedievalCatalog.extent=new double[]{48,48,48,-16,-16,-16};
        plate();
        meal.run();
        var textures=MedievalCatalog.textures;
        textures.put("particle","minecraft:block/"+IVORY);
        MedievalCatalog.write(MedievalCatalog.ROOT+"models/item/"+id+".json",
            "{\"parent\":\"minecraft:block/block\","+DISPLAY+",\"textures\":"+MedievalCatalog.dictionary(textures)
            +",\"elements\":["+String.join(",",MedievalCatalog.mesh.elements(id))+"]}");
        MedievalCatalog.write(MedievalCatalog.ROOT+"items/"+id+".json",
            "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"crafttheages:item/"+id+"\"}}");
        MedievalCatalog.locale.put("item.crafttheages."+id,label);
    }

    private static void plate(){
        // A recessed ivory well, stepped pewter lip, cobalt band and four gilt studs.
        MedievalCatalog.b(METAL,4,8,4,12,8.375,12);
        for(int i=-3;i<=3;i++){
            double lo=1.5+Math.abs(i),hi=16-lo;
            double z=i<=0?4.5+i:10.5+i,end=i==0?11.5:z+1;
            MedievalCatalog.b(IVORY,lo,8.375,z,hi,TOP,end);
            for(double x:new double[]{lo,hi-.75})
                MedievalCatalog.b(METAL,x,TOP,z,x+.75,9.25,end);
            if(Math.abs(i)==3)MedievalCatalog.b(METAL,lo+.75,TOP,z,hi-.75,9.25,end);
        }
        for(double p:new double[]{1.625,13.875}){
            MedievalCatalog.b(BLUE,5,9.25,p,11,9.375,p+.5);
            MedievalCatalog.b(BLUE,p,9.25,5,p+.5,9.375,11);
            MedievalCatalog.b(GOLD,7.5,9.375,p,8.5,9.5,p+.5);
            MedievalCatalog.b(GOLD,p,9.375,7.5,p+.5,9.5,8.5);
        }
    }

    // Heights below are measured from the serving surface.
    private static void food(String texture,double x,double y,double z,double X,double Y,double Z){
        MedievalCatalog.b(texture,x,TOP+y,z,X,TOP+Y,Z);
    }
    private static void sprig(double x,double z){
        food(LEAF,x,0,z,x+1.5,.25,z+.5);
        food(HERB,x+.5,0,z+.5,x+1,.375,z+1.5);
        food(HERB,x+1.5,0,z-.5,x+2.25,.25,z+.5);
    }
    private static void bread(){
        food(TOAST,4,0,6,12,1.75,10);
        food(TOAST,4.75,0,5.25,11.25,1.75,10.75);
        food(CRUST,4.75,1.75,6,11.25,2.5,10);
        food(TOAST,5.5,2.5,6.5,10.5,2.875,9.5);
        // Three slashes in the crust reveal the soft centre of the loaf.
        for(double x:new double[]{5.5,7.5,9.5}){
            food(CRUMB,x,2.875,6.75,x+.625,3,8);
            food(CRUMB,x+.375,2.875,8,x+1,3,9.25);
        }
    }
    private static void cheese(){
        for(int i=0;i<6;i++)
            food(BUTTER,5+i,0,5+i*.5,6+i,2.25,11-i*.5);
        food(CRUST,4.375,0,5,5,2.5,11);
        food(TOAST,5.5,2.25,6.25,6.5,2.375,7.25);
        food(TOAST,6.5,2.25,8.5,7.5,2.375,9.5);
        food(TOAST,8.5,2.25,7.5,9.25,2.375,8.25);
        for(int i=0;i<3;i++)
            food("purple_wool",10+i*.75,0,5+i%2,10.875+i*.75,.875,5.875+i%2);
        sprig(9,10.5);
    }
    private static void smoked(){
        // Overlapping thick-cut rashers with a ribbon of fat and dark smoked edges.
        for(int i=0;i<3;i++){
            double x=4.5+i*.5,z=5+i*2;
            food(CHAR,x,0,z,x+6,1.125,z+2.5);
            food(BROWN,x+.25,1.125,z+.25,x+5.75,1.5,z+2);
            food(FAT,x+.25,1.5,z+.5,x+4,1.625,z+.875);
            food(FAT,x+4,1.5,z+.875,x+5.75,1.625,z+1.25);
        }
    }
    private static void steak(){
        food(CHAR,4,0,6,12,1.25,10);
        food(CHAR,4.75,0,5,10,1.25,11);
        food(BROWN,4.5,1.25,6,11.5,1.875,9.5);
        food(BROWN,5,1.25,5.5,9.5,1.875,10.5);
        food(FAT,4,1.25,6,4.5,1.75,9.5);
        for(double x:new double[]{5.5,7.5,9.5}){
            food(CHAR,x,1.875,6,x+.5,2,8);
            food(CHAR,x+.5,1.875,8,x+1,2,9.5);
        }
        sprig(10,10.75);
    }
    private static void chop(){
        food("terracotta",4,0,6,10.75,1.5,10);
        food("terracotta",4.75,0,5,9.5,1.5,11);
        food("pink_terracotta",5,1.5,5.75,9.5,2,10.25);
        food(FAT,4,1.5,6,5,2,10);
        food(FAT,5,1.5,10.25,9.5,2,11);
        food(IVORY,9.5,.5,6.25,12,1.75,7.5);
        food(IVORY,11.75,.5,5.75,12.75,1.75,8);
        for(int z:new int[]{7,9})food(BROWN,5.75,2,z,9,2.125,z+.375);
        sprig(10.25,10);
    }
    private static void potato(){
        food(CHAR,4,0,6,12,1.625,10);
        food(TOAST,5,0,5.25,11,2.5,10.75);
        food(TOAST,4.5,1.625,6,11.5,2.25,10);
        food(CRUMB,5.25,2.5,6.5,10.75,2.875,9.5);
        food(IVORY,6,2.875,6.875,10,3.125,9.125);
        food(BUTTER,7,3.125,7.125,9,3.75,8.875);
        for(double x:new double[]{6.25,9.375}){
            food(LEAF,x,3.125,7.25,x+.375,3.25,8);
            food(HERB,x,3.125,8.375,x+.5,3.25,8.75);
        }
    }
    private static void cod(){
        food(METAL,4.75,0,6.5,12,1.25,9.5);
        food(CRUMB,6,0,5.875,10.75,1.75,10.125);
        food(IVORY,6.25,1.75,6.25,10.5,2,9.75);
        food(METAL,3.25,.375,6,4.25,1.125,10);
        food(METAL,4.25,.375,7,4.75,1.125,9);
        food("black_wool",11,1.25,7,11.625,1.5,7.625);
        for(double x:new double[]{7,8.25,9.5})food(TOAST,x,2,7,x+.375,2.125,9);
        food(BUTTER,8,0,10.625,10.5,.625,11.625);
        food(CRUMB,8.375,.625,10.625,10.125,1,11.625);
        sprig(5.5,5);
    }
}
