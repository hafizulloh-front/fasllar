package uz.fasllar.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import uz.fasllar.Fasllar;

/** Bosh, yelka va shamol urgan tomonga qor yopishadi (zirh ustidan ham). */
public class SnowOnPlayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    static final ResourceLocation WHITE = new ResourceLocation(Fasllar.ID, "textures/misc/white.png");

    private final ModelPart head = box(-4.6f, -9.6f, -4.6f, 9.2f, 1, 9.2f);
    private final ModelPart rightShoulder = box(-4, -3.2f, -2.6f, 5.2f, 1, 5.2f);
    private final ModelPart leftShoulder = box(-1.2f, -3.2f, -2.6f, 5.2f, 1, 5.2f);
    private final ModelPart front = box(-3.5f, 1, -3.3f, 7, 8, 0.2f);
    private final ModelPart back = box(-3.5f, 1, 3.1f, 7, 8, 0.2f);
    private final ModelPart rightSide = box(-4.3f, -1, -2, 0.2f, 8, 4);
    private final ModelPart leftSide = box(4.1f, -1, -2, 0.2f, 8, 4);

    public SnowOnPlayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static ModelPart box(float x, float y, float z, float w, float h, float d) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("b",
                CubeListBuilder.create().texOffs(0, 0).addBox(x, y, z, w, h, d), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("b");
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbAmount, float partial, float age, float yaw, float pitch) {
        if (player.isInvisible()) return;
        SnowCover s = SnowCover.of(player);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        draw(pose, vc, light, m.head, head, s.top);
        draw(pose, vc, light, m.rightArm, rightShoulder, s.top);
        draw(pose, vc, light, m.leftArm, leftShoulder, s.top);
        draw(pose, vc, light, m.body, front, s.front);
        draw(pose, vc, light, m.body, back, s.back);
        draw(pose, vc, light, m.rightArm, rightSide, s.right);
        draw(pose, vc, light, m.leftArm, leftSide, s.left);
    }

    private static void draw(PoseStack pose, VertexConsumer vc, int light, ModelPart anchor,
                             ModelPart snow, float amount) {
        if (amount < 0.05f) return;
        pose.pushPose();
        anchor.translateAndRotate(pose);
        snow.render(pose, vc, light, OverlayTexture.NO_OVERLAY, 0.95f, 0.97f, 1f, amount * 0.9f);
        pose.popPose();
    }
}
