package ages;

import ages.forest.Forest;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ToolMaterial;

public final class Woodcraft {
    public static void register(){
        var flint=new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL,60,4,0,3,ItemTags.STONE_TOOL_MATERIALS);
        Ages.add("flint_hatchet",p->p.axe(flint,3,-3));
        Ages.add("cut_branch",p->p.stacksTo(64));
        Camping.flintHatchet=Ages.item("flint_hatchet");
        Camping.cutBranch=Ages.item("cut_branch");
        Woodshop.register();
        Forest.harvesting();
    }
    private Woodcraft(){}
}
