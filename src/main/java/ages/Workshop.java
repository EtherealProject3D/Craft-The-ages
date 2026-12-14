package ages;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

// Top slots are read-only controls. Never pass their clicks to ChestMenu's transfer code.
final class Workshop extends ChestMenu {
    private final ServerPlayer owner;
    private final BlockPos pos;
    private final Block block;
    private final SimpleContainer panel;
    private final Kiln kiln;
    private String tier="copper";
    private int lastTime=-1;

    static boolean open(ServerPlayer p,BlockPos pos,BlockState s) {
        Block b=s.getBlock();
        boolean books=b==Blocks.ENCHANTING_TABLE&&p.isSecondaryUseActive();
        boolean forge=s.is(BlockTags.ANVIL)||b==Metals.BLOCKS.get("copper_anvil");
        if(!books&&!forge&&!(b instanceof KilnBlock))return false;
        if(!p.level().mayInteract(p,pos))return false;
        var title=books?"Books · hotbar 1 + 2":forge?b==Metals.BLOCKS.get("copper_anvil")?"Copper anvil":"Iron anvil":b.getName().getString();
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new Workshop(id,p,pos,new SimpleContainer(36)),Component.literal(title)));
        return true;
    }
    Workshop(int id,ServerPlayer player,BlockPos pos,SimpleContainer panel){
        super(MenuType.GENERIC_9x4,id,player.getInventory(),panel,4);
        this.owner=player; this.pos=pos.immutable(); this.panel=panel;
        block=owner.level().getBlockState(pos).getBlock();
        kiln=owner.level().getBlockEntity(pos) instanceof Kiln k?k:null;
        paint();
    }
    static int available(ServerPlayer p,Item item){
        return p.getInventory().getNonEquipmentItems().stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
    }
    static void spend(ServerPlayer p,Item item,int amount){
        if(available(p,item)<amount)throw new IllegalStateException("Insufficient materials");
        for(var s:p.getInventory().getNonEquipmentItems()){
            if(!s.is(item))continue;
            int take=Math.min(amount,s.getCount());
            s.shrink(take);
            amount-=take;
            if(amount==0)break;
        }
        p.getInventory().setChanged();
    }
    static void give(ServerPlayer p,ItemStack stack){
        if(!p.getInventory().add(stack)&&!stack.isEmpty())p.drop(stack,false,Prediction.SERVER_ONLY);
    }
    @Override public boolean stillValid(Player p){
        return p==owner&&owner.level().getBlockState(pos).is(block)&&owner.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)<=64
            &&(!(block instanceof KilnBlock)||kiln!=null&&!kiln.isRemoved()&&owner.level().getBlockEntity(pos)==kiln);
    }
    @Override public ItemStack quickMoveStack(Player player,int i){return ItemStack.EMPTY;}
    private void icon(int slot,ItemStack s,String... lines){
        ItemStack copy=s.copy();
        copy.set(DataComponents.LORE,new ItemLore(Arrays.stream(lines).map(t->(Component)Component.literal(t)).toList()));
        panel.setItem(slot,copy);
    }
    private boolean copper(){return block==Metals.BLOCKS.get("copper_anvil");}
    private int tierCount(){return copper()?3:Metals.TIERS.size();}
    private void paint(){
        panel.clearContent();
        if(kiln!=null){
            lastTime=kiln.remaining;
            for(int i=0;i<Kiln.RECIPES.size();i++){
                var j=Kiln.RECIPES.get(i);
                if(kiln.supports(j))icon(i,j.result(),j.tier()==0?"Cure in place":j.materials(),
                    j.hot()?"Mineral coal only":j.tier()==0||j.output().equals("brick")?"Charcoal or coal":"Wood, charcoal or coal",
                    j.seconds()+" s each · click 1 / right-click up to 4");
            }
            if(!kiln.ready.isEmpty()){
                icon(31,kiln.ready,"Click to collect");
                icon(30,new ItemStack(Items.STAINED_GLASS_PANE.lime()),"Batch ready");
                icon(32,new ItemStack(Items.STAINED_GLASS_PANE.lime()),"Batch ready");
            }
            else if(kiln.remaining>0){
                icon(31,kiln.pending,"Firing · "+kiln.remaining+" seconds left");
                icon(30,new ItemStack(Items.BLAZE_POWDER),"Firing");
                icon(32,new ItemStack(Items.CLOCK),kiln.remaining+" seconds left");
            }
            else icon(31,new ItemStack(Items.CLOCK),"Idle · costs come from inventory","One fuel per batch · wood fires one");
        }else if(block==Blocks.ENCHANTING_TABLE){
            var a=owner.getInventory().getItem(0);
            var b=owner.getInventory().getItem(1);
            icon(10,a.isEmpty()?new ItemStack(Items.PAPER):a,"Target in hotbar 1");
            icon(12,b.isEmpty()?new ItemStack(Items.BOOK):b,"Source book in hotbar 2");
            var preview=Binding.combine(a,b,Binding.shelves(owner.level(),pos));
            icon(15,preview.stack().isEmpty()?new ItemStack(Items.BARRIER):preview.stack(),preview.message(),
                "Effective shelves: "+Binding.shelves(owner.level(),pos),"Click here to bind");
        }else{
            for(int i=0;i<tierCount();i++){
                var t=Metals.TIERS.get(i);
                ItemStack button=new ItemStack(Metals.metal(t));
                if(t.equals(tier))button.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
                icon(i,button,t.equals(tier)?"Selected":"Select this metal");
            }
            for(int i=0;i<Metals.SHAPES.size();i++)icon(9+i,new ItemStack(Metals.lookup(Metals.component(tier,i))),
                "Forge for "+Metals.COST[i]+" × "+Metals.metal(tier).getDefaultInstance().getHoverName().getString(),
                i>=7?"Finished armor":"Finish at a crafting table");
            icon(29,new ItemStack(Items.ANVIL),"Repair item in hotbar 1","Costs one matching material");
            icon(33,new ItemStack(Items.NAME_TAG),"Rename an item");
        }
    }
    @Override public void broadcastChanges(){
        if(kiln!=null&&(lastTime!=kiln.remaining||kiln.remaining==0&&panel.getItem(31).is(Items.CLOCK)!=kiln.ready.isEmpty()))paint();
        super.broadcastChanges();
    }
    @Override public void clicked(int slot,int button,ContainerInput type,Player player){
        if(!stillValid(player))return;
        if(slot>=0&&slot<36&&type==ContainerInput.PICKUP&&getCarried().isEmpty()&&!panel.getItem(slot).isEmpty()){
            String status=act(slot,button==1);
            if(status!=null)owner.sendOverlayMessage(Component.literal(status));
            if(owner.containerMenu!=this)return;
            paint();
        }
        broadcastFullState();
    }
    private String act(int slot,boolean batch){
        if(kiln!=null){
            if(slot==31){kiln.collect(owner);return null;}
            if(slot>=Kiln.RECIPES.size())return null;
            return kiln.start(owner,Kiln.RECIPES.get(slot),batch&&kiln.tier()!=0?4:1)?"Firing":"Check fuel, ingredients and output";
        }
        if(block==Blocks.ENCHANTING_TABLE)return slot==15?Binding.apply(owner,pos):null;
        if(slot<tierCount()){tier=Metals.TIERS.get(slot);return null;}
        if(slot==29)return repair(owner,copper());
        if(slot==33){
            owner.openMenu(new SimpleMenuProvider((id,inv,user)->new NameMenu(id,inv,ContainerLevelAccess.create(owner.level(),pos),block),
                Component.literal("Rename · no XP")));
            return null;
        }
        int index=slot-9;
        if(index<0||index>=Metals.SHAPES.size())return null;
        return forge(owner,tier,index);
    }
    static String forge(ServerPlayer p,String tier,int index){
        Item material=Metals.metal(tier);
        if(available(p,material)<Metals.COST[index])return "Missing material";
        spend(p,material,Metals.COST[index]);
        give(p,new ItemStack(Metals.lookup(Metals.component(tier,index))));
        if(p.connection!=null&&index<7)p.awardRecipesByKey(java.util.List.of(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,Ages.id(tier+"_"+Metals.SHAPES.get(index)))));
        return "Forged";
    }
    static String repair(ServerPlayer p,boolean copper){
        ItemStack target=p.getInventory().getItem(0);
        if(Metals.refined(target))return "Tool steel must be recycled";
        Item material=Metals.REPAIR.get(target.getItem());
        if(!target.isDamaged()||material==null)return "Put damaged equipment in hotbar 1";
        if(copper&&material!=Items.COPPER_INGOT&&material!=Items.IRON_INGOT&&material!=Ages.item("bronze_ingot"))return "Requires an iron anvil";
        if(available(p,material)==0)return "Need "+material.getDefaultInstance().getHoverName().getString();
        spend(p,material,1);
        int divisor=material==Ages.item("mild_steel_ingot")?2:4;
        target.setDamageValue(Math.max(0,target.getDamageValue()-target.getMaxDamage()/divisor));
        return "Repaired";
    }
    static final class NameMenu extends AnvilMenu {
        private final Block block;
        NameMenu(int id,Inventory inv,ContainerLevelAccess access,Block block){super(id,inv,access);this.block=block;}
        @Override protected boolean isValidBlock(BlockState s){return s.is(block);}
        @Override protected boolean mayPickup(Player p,boolean present){return present&&inputSlots.getItem(1).isEmpty();}
        @Override public void createResult(){
            if(!inputSlots.getItem(1).isEmpty()){resultSlots.setItem(0,ItemStack.EMPTY);return;}
            super.createResult();
            if(!resultSlots.getItem(0).isEmpty()){
                // Preserve existing work history when only changing a label.
                var cost=DataComponents.REPAIR_COST;
                resultSlots.getItem(0).set(cost,inputSlots.getItem(0).getOrDefault(cost,0));
            }
        }
        @Override protected void onTake(Player p,ItemStack result){inputSlots.setItem(0,ItemStack.EMPTY);}
    }
}
