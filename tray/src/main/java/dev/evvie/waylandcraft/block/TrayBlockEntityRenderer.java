package dev.evvie.waylandcraft.block;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.evvie.waylandcraft.desktop.TrayItem;
import dev.evvie.waylandcraft.desktop.TrayManager;
import dev.evvie.waylandcraft.tray.TrayAddon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

public class TrayBlockEntityRenderer implements BlockEntityRenderer<TrayBlockEntity, TrayBlockRenderState> {

	private static final float ICON_SIZE = 0.22f;
	private static final float ICON_GAP = 0.05f;
	private static final float FLOAT_HEIGHT = 1.25f;

	public TrayBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {}

	@Override
	public TrayBlockRenderState createRenderState() {
		return new TrayBlockRenderState();
	}

	@Override
	public void extractRenderState(TrayBlockEntity entity, TrayBlockRenderState state, float partialTicks, Vec3 camPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState.extractBase(entity, state, crumbling);
		TrayManager mgr = TrayAddon.trayManager;
		if(mgr == null) {
			state.icons = List.of();
			state.iconsVersion = -1;
			return;
		}
		if(mgr.version == state.iconsVersion) return; // список не изменился с прошлого кадра
		state.iconsVersion = mgr.version;
		List<Identifier> icons = new ArrayList<>();
		for(TrayItem item : mgr.items()) {
			Identifier icon = item.getIcon();
			if(icon != null) icons.add(icon);
		}
		state.icons = icons;
	}

	@Override
	public void submit(TrayBlockRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camState) {
		List<Identifier> icons = state.icons;
		if(icons.isEmpty()) return;

		float totalWidth = icons.size() * ICON_SIZE + (icons.size() - 1) * ICON_GAP;
		float startX = -totalWidth / 2f;

		poseStack.pushPose();
		// center above block, then billboard toward camera
		poseStack.translate(0.5, FLOAT_HEIGHT, 0.5);
		poseStack.mulPose(camState.orientation);

		for(int i = 0; i < icons.size(); i++) {
			float x = startX + i * (ICON_SIZE + ICON_GAP);
			poseStack.pushPose();
			poseStack.translate(x, -ICON_SIZE / 2f, 0);
			collector.submitCustomGeometry(poseStack, RenderTypes.itemTranslucent(icons.get(i)), new IconRenderer(state.lightCoords));
			poseStack.popPose();
		}

		poseStack.popPose();
	}

	private record IconRenderer(int light) implements SubmitNodeCollector.CustomGeometryRenderer {

		@Override
		public void render(Pose pose, VertexConsumer buffer) {
			Vector3f p1 = pose.pose().transformPosition(0, ICON_SIZE, 0, new Vector3f());
			Vector3f p2 = pose.pose().transformPosition(0, 0, 0, new Vector3f());
			Vector3f p3 = pose.pose().transformPosition(ICON_SIZE, 0, 0, new Vector3f());
			Vector3f p4 = pose.pose().transformPosition(ICON_SIZE, ICON_SIZE, 0, new Vector3f());
			Vector3f normal = pose.transformNormal(0, 0, 1, new Vector3f());
			int overlay = OverlayTexture.NO_OVERLAY;
			int color = ARGB.white(1.0f);

			// Front face
			buffer.addVertex(p1.x, p1.y, p1.z, color, 0f, 0f, overlay, light, normal.x, normal.y, normal.z);
			buffer.addVertex(p2.x, p2.y, p2.z, color, 0f, 1f, overlay, light, normal.x, normal.y, normal.z);
			buffer.addVertex(p3.x, p3.y, p3.z, color, 1f, 1f, overlay, light, normal.x, normal.y, normal.z);
			buffer.addVertex(p4.x, p4.y, p4.z, color, 1f, 0f, overlay, light, normal.x, normal.y, normal.z);
			// Back face
			buffer.addVertex(p1.x, p1.y, p1.z, color, 0f, 0f, overlay, light, -normal.x, -normal.y, -normal.z);
			buffer.addVertex(p4.x, p4.y, p4.z, color, 1f, 0f, overlay, light, -normal.x, -normal.y, -normal.z);
			buffer.addVertex(p3.x, p3.y, p3.z, color, 1f, 1f, overlay, light, -normal.x, -normal.y, -normal.z);
			buffer.addVertex(p2.x, p2.y, p2.z, color, 0f, 1f, overlay, light, -normal.x, -normal.y, -normal.z);
		}
	}
}
