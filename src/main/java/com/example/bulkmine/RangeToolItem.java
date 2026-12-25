package com.example.bulkmine;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** 右クリックで範囲の設定画面を開くアイテム。 */
public class RangeToolItem extends Item {
    /** クライアント側で画面を開く処理を入れる(サーバーでは何もしない)。 */
    public static Runnable openScreen = () -> {
    };

    public RangeToolItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) {
            openScreen.run();
        }
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }
}
