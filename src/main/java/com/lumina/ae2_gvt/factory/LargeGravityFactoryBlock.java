package com.lumina.ae2_gvt.factory;

import java.util.Map;

import com.lumina.ae2_gvt.blockentities.BlockEntities;
import com.lumina.ae2_gvt.menus.Menus;

import appeng.api.ids.AEComponents;
import appeng.api.implementations.items.IMemoryCard;
import appeng.api.implementations.items.MemoryCardMessages;
import appeng.items.tools.MemoryCardItem;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.util.InteractionUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Controller of the large gravity factory ({@link LargeGravityFactory}): goes in the middle of the bottom
 * layer's front, facing out (placed facing the player). Its screen is lit while the machine works.
 */
public class LargeGravityFactoryBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WORKING = BooleanProperty.create("working");

    /** the key on a memory card; the value is the number of doublings */
    private static final String PARALLEL_SETTING = "ae2_gvt:parallel_steps";

    public LargeGravityFactoryBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WORKING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WORKING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** AE2's memory card: sneaking takes the parallel onto the card, else the card's is set here. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof IMemoryCard card))
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof LargeGravityFactoryBlockEntity factory) {
            if (InteractionUtil.isInAlternateUseMode(player)) {
                MemoryCardItem.clearCard(stack);
                stack.set(AEComponents.EXPORTED_SETTINGS_SOURCE, getName());
                stack.set(AEComponents.EXPORTED_SETTINGS, Map.of(PARALLEL_SETTING, Integer.toString(factory.parallelSteps())));
                card.notifyUser(player, MemoryCardMessages.SETTINGS_SAVED);
            } else {
                var settings = stack.get(AEComponents.EXPORTED_SETTINGS);
                if (settings != null && settings.containsKey(PARALLEL_SETTING)) {
                    factory.setParallelSteps(Integer.parseInt(settings.get(PARALLEL_SETTING)));
                    card.notifyUser(player, MemoryCardMessages.SETTINGS_LOADED);
                } else {
                    card.notifyUser(player, MemoryCardMessages.INVALID_MACHINE);
                }
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /** An incomplete machine opens too: its screen says what is wrong. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof LargeGravityFactoryBlockEntity factory) {
            MenuOpener.open(Menus.LARGE_GRAVITY_FACTORY.get(), player, MenuLocators.forBlockEntity(factory));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeGravityFactoryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != BlockEntities.LARGE_GRAVITY_FACTORY.get() ? null
                : (l, pos, s, be) -> LargeGravityFactoryBlockEntity.serverTick(l, pos, s, (LargeGravityFactoryBlockEntity) be);
    }
}
