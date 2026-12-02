package com.example.ysmbody.client;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.entity.HollowBodyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

public class HollowBodyRenderer extends EntityRenderer<HollowBodyEntity> {
    public HollowBodyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    protected boolean shouldShowName(HollowBodyEntity entity) {
        return false;
    }

    @Override
    public void render(HollowBodyEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getBodyStack();
        BodyContents contents = stack.isEmpty() ? null : stack.get(YsmBodyMod.BODY_CONTENTS.get());
        if (contents == null) {
            contents = BodyContents.createFresh("default", "-", "空体怪", "空体怪");
        }

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float headYawOffset = Mth.wrapDegrees(headYaw - bodyYaw);
        float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        boolean moving = entity.getDeltaMovement().horizontalDistanceSqr() > 0.0004;
        String anim = moving ? "walk" : "idle";

        YsmDummyRenderer.renderYsmModel(
                "hollow_" + entity.getId(),
                contents,
                bodyYaw,
                headYawOffset,
                headPitch,
                false,
                anim,
                false,
                0,
                partialTick,
                poseStack,
                buffer,
                packedLight
        );
    }

    @Override
    public ResourceLocation getTextureLocation(HollowBodyEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
