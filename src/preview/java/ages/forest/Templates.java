package ages.forest;

import java.util.*;
import net.minecraft.resources.Identifier;

/** ReTerraForged is optional. Only intercept unambiguous tree template lists. */
public final class Templates {
    private static final Map<Object,Optional<TreeForm.Species>> TYPES=Collections.synchronizedMap(new WeakHashMap<>());
    public static TreeForm.Species species(Object feature){
        return TYPES.computeIfAbsent(feature,Templates::read).orElse(null);
    }
    private static Optional<TreeForm.Species> read(Object feature){
        try{
            var config=feature.getClass().getMethod("config").invoke(feature);
            var templates=(List<?>)config.getClass().getMethod("templates").invoke(config);
            TreeForm.Species match=null;
            for(Object value:templates){
                if(!(value instanceof Identifier key)||!key.getNamespace().equals("reterraforged"))return Optional.empty();
                String[] path=key.getPath().split("/");
                if(path.length<4||!path[0].equals("structures")||!path[1].equals("trees"))return Optional.empty();
                var tree=TreeForm.Species.valueOf(path[2].toUpperCase(Locale.ROOT));
                if(match!=null&&match!=tree)return Optional.empty();
                match=tree;
            }
            return Optional.ofNullable(match);
        }catch(ReflectiveOperationException|IllegalArgumentException e){return Optional.empty();}
    }
    private Templates(){}
}
