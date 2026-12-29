package ages.town;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

public final class TrafficTest {
    @GameTest public void wardrobes(GameTestHelper h) throws java.io.IOException {
        var seen=new java.util.HashSet<Integer>();
        for(var role:Resident.Trade.values()){
            var group=new java.util.ArrayList<Visitor>();
            int count=Visitor.skinCount(role);
            for(int i=0;i<count;i++){
                String file="/assets/crafttheages/textures/entity/resident/"+role.name().toLowerCase(java.util.Locale.ROOT)
                    +(i==0?"":"_"+i)+".png";
                try(var stream=TrafficTest.class.getResourceAsStream(file)){
                    h.assertTrue(stream!=null,"Missing "+file);
                    var image=javax.imageio.ImageIO.read(stream);
                    h.assertTrue(image.getWidth()==64&&image.getHeight()==64,"Wrong dimensions "+file);
                    h.assertTrue(seen.add(java.util.Arrays.hashCode(image.getRGB(0,0,64,64,null,0,64))),"Duplicate "+file);
                }
                var v=new Visitor(TownPreview.VISITOR,h.getLevel());
                v.dress(role,7,group);
                h.assertTrue(v.trade()==role&&v.appearance()>=0&&v.appearance()<count,"Invalid outfit for "+role);
                h.assertTrue(group.stream().noneMatch(o->o.appearance()==v.appearance()),"Repeated an available look for "+role);
                group.add(v);
            }
        }
        System.out.println("Distinct street and specialist skins: "+seen.size());
        h.succeed();
    }

    // Replace only the schedule with a fixed destination. Ground navigation,
    // door handling, collision, movement controls and server ticks stay live.
    private static final class Walker extends Resident {
        final BlockPos goal;
        boolean crossed;
        Walker(ServerLevel w, BlockPos start, BlockPos goal) {
            super(TownPreview.RESIDENT, w);
            this.goal = goal;
            snapTo(start, 0, 0);
        }
        boolean arrived() { return distanceToSqr(Vec3.atBottomCenterOf(goal)) < .40; }
        @Override protected void customServerAiStep(ServerLevel w) {
            if (traffic.yieldDoor(w, this)) return;
            if (arrived()) getNavigation().stop();
            else traffic.navigate(w, this, goal, 1);
        }
    }

    @GameTest(maxTicks=240) public void leftHinge(GameTestHelper h) {
        crossing(h, Direction.SOUTH, DoorHingeSide.LEFT, false, false);
    }
    @GameTest(maxTicks=240) public void rightHinge(GameTestHelper h) {
        crossing(h, Direction.EAST, DoorHingeSide.RIGHT, false, false);
    }
    @GameTest(maxTicks=240) public void preOpened(GameTestHelper h) {
        crossing(h, Direction.SOUTH, DoorHingeSide.RIGHT, true, false);
    }
    @GameTest(maxTicks=550) public void tavernRush(GameTestHelper h) {
        crossing(h, Direction.SOUTH, DoorHingeSide.RIGHT, false, true);
    }

    private void crossing(GameTestHelper h, Direction inward, DoorHingeSide hinge, boolean initiallyOpen, boolean busy) {
        var w = h.getLevel();
        var door = h.absolutePos(new BlockPos(3, 1, 3));
        var side = inward.getClockWise();
        // Enclose the floor so walking through the single door is the only route.
        for (int x=0; x<8; x++) for (int z=0; z<8; z++) {
            var base = h.absolutePos(new BlockPos(x, 0, z));
            w.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
            if (x==0 || z==0 || x==7 || z==7 || (inward==Direction.SOUTH ? z==3 : x==3))
                for (int y=1; y<=3; y++) w.setBlockAndUpdate(base.above(y), Blocks.OAK_PLANKS.defaultBlockState());
        }
        var state = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, inward)
            .setValue(DoorBlock.HINGE, hinge).setValue(DoorBlock.OPEN, initiallyOpen);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        w.setBlock(door, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), flags);
        w.setBlock(door.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), flags);
        var outside = door.relative(inward.getOpposite());
        var inside = door.relative(inward);
        h.assertTrue(FootTraffic.open(w, outside.relative(side), null), "Clear pavement should be available");
        h.assertTrue(!FootTraffic.open(w, outside, null), "Outside approach must stay clear");
        h.assertTrue(!FootTraffic.open(w, inside, null), "Inside approach must stay clear");
        w.setBlockAndUpdate(inside, Blocks.CARPET.red().defaultBlockState());
        if(initiallyOpen){
            var keeper=new Walker(w,outside,inside);
            keeper.uniform(Resident.Trade.TAVERN);
            h.assertTrue(!keeper.walkAisle(w,inside),"Bar staff bypassed the queue at an open door");
            var waiter=new Visitor(TownPreview.VISITOR,w);
            waiter.dress(keeper.trade(),keeper.appearance()-7L*keeper.trade().ordinal(),java.util.List.of(keeper));
            h.assertTrue(waiter.appearance()!=Math.floorMod(keeper.appearance(),Visitor.skinCount(keeper.trade())),
                "Server repeated the keeper's outfit");
        }
        if(busy)for(int x=-2;x<=2;x++)
            w.setBlockAndUpdate(inside.relative(side,x), Blocks.CARPET.red().defaultBlockState());
        var crowd=new java.util.ArrayList<Walker>();
        for(int x:busy?new int[]{-2,0,2}:new int[]{2}){
            var a=outside.relative(inward.getOpposite()).relative(side,x);
            var b=inside.relative(inward,busy?2:1).relative(side,-x);
            crowd.add(new Walker(w,a,b));
            crowd.add(new Walker(w,b,a));
        }
        for(var actor:crowd)h.assertTrue(w.addFreshEntity(actor),"Could not spawn walker");
        h.onEachTick(new Runnable() {
            int settled;
            @Override public void run() {
                // Visitor.register calls FootTraffic.closeDoors every four server ticks.
                boolean open = w.getBlockState(door).getValue(DoorBlock.OPEN);
                int crossing=0;
                for(var actor:crowd)if(actor.blockPosition().equals(door)){
                    actor.crossed=true;
                    crossing++;
                }
                h.assertTrue(crossing<=1, "Two walkers in the same doorway");
                h.assertTrue(open || crossing==0, "Closed on a pedestrian");
                h.assertTrue(!initiallyOpen || open, "Closed a door left open by the player");
                if (crowd.stream().allMatch(Walker::arrived)) settled++;
                else settled=0;
                if (settled>=32 && open==initiallyOpen) {
                    h.assertTrue(crowd.stream().allMatch(a->a.crossed), "Missed threshold crossing");
                    h.assertTrue(w.getBlockState(door.above()).getValue(DoorBlock.OPEN)==open, "Door halves disagree");
                    System.out.println("TRAFFIC PASS "+inward+" "+hinge+" initiallyOpen="+initiallyOpen+" walkers="+crowd.size()+" tick="+h.getTick());
                    h.succeed();
                } else if (h.getTick()>=(busy?540:230)) {
                    h.fail("Stalled at "+door+" open="+open+" positions="+crowd.stream().map(Walker::position).toList());
                }
            }
        });
    }
}
