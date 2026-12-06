package com.example.hpview;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Клиентский мод: рисует над каждым игроком рядом табличку с его здоровьем,
 * бронёй и прочностью каждой части брони.
 */
public class HpViewClient implements ClientModInitializer {

	/** Радиус показа в блоках. */
	private static final double RANGE = 64.0;
	/** Показывать только игроков, которых видно (не через стены). */
	private static final boolean ONLY_VISIBLE = true;

	private static final EquipmentSlot[] ARMOR_SLOTS = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private static final int CELL = 22; // ширина клетки под одну часть брони

	@Override
	public void onInitializeClient() {
		HudRenderCallback.EVENT.register((graphics, tickCounter) ->
			render(graphics, tickCounter.getGameTimeDeltaPartialTick(true)));
	}

	private static void render(GuiGraphics graphics, float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		// Табличка считается для вида от первого лица
		if (!mc.options.getCameraType().isFirstPerson()) {
			return;
		}

		Vec3 eye = mc.player.getEyePosition(partialTick);
		double yaw = Math.toRadians(mc.player.getViewYRot(partialTick));
		double pitch = Math.toRadians(mc.player.getViewXRot(partialTick));

		// Направления камеры: вперёд, вправо, вверх
		Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 up = right.cross(forward);

		double tanHalfFov = Math.tan(Math.toRadians(mc.options.fov().get()) / 2.0);
		int screenW = graphics.guiWidth();
		int screenH = graphics.guiHeight();
		double aspect = (double) screenW / (double) screenH;

		for (AbstractClientPlayer p : mc.level.players()) {
			if (p == mc.player || p.isSpectator() || p.isInvisible()) {
				continue;
			}
			if (mc.player.distanceTo(p) > RANGE) {
				continue;
			}
			if (ONLY_VISIBLE && !mc.player.hasLineOfSight(p)) {
				continue;
			}

			// Точка над головой игрока
			Vec3 target = p.getPosition(partialTick).add(0, p.getBbHeight() + 0.4, 0);
			Vec3 d = target.subtract(eye);

			double zc = d.dot(forward);
			if (zc < 0.3) {
				continue; // игрок позади
			}
			double xc = d.dot(right);
			double yc = d.dot(up);

			double ndcX = xc / (zc * tanHalfFov * aspect);
			double ndcY = yc / (zc * tanHalfFov);
			int sx = (int) ((ndcX * 0.5 + 0.5) * screenW);
			int sy = (int) ((0.5 - ndcY * 0.5) * screenH);

			drawPlate(graphics, mc, p, sx, sy);
		}
	}

	private static void drawPlate(GuiGraphics graphics, Minecraft mc, AbstractClientPlayer p, int cx, int bottom) {
		float hp = p.getHealth();
		float maxHp = p.getMaxHealth();
		float absorb = p.getAbsorptionAmount();
		int armor = p.getArmorValue();

		String hpText = Math.round(hp) + "/" + Math.round(maxHp);
		if (absorb > 0) {
			hpText += " +" + Math.round(absorb);
		}
		String line = p.getName().getString() + "  HP " + hpText + "  Armor " + armor;

		int lineWidth = mc.font.width(line);
		int width = Math.max(lineWidth, ARMOR_SLOTS.length * CELL) + 8;
		int height = 42;
		int left = cx - width / 2;
		int top = bottom - height;

		// Фон
		graphics.fill(left, top, left + width, top + height, 0x90000000);

		// Цвет HP: зелёный -> жёлтый -> красный
		float ratio = maxHp > 0 ? hp / maxHp : 0;
		int hpColor;
		if (ratio > 0.6f) {
			hpColor = 0xFF55FF55;
		} else if (ratio > 0.3f) {
			hpColor = 0xFFFFFF55;
		} else {
			hpColor = 0xFFFF5555;
		}
		graphics.drawString(mc.font, line, cx - lineWidth / 2, top + 3, hpColor);

		// Части брони: иконка и прочность в процентах
		int rowStart = cx - (ARMOR_SLOTS.length * CELL) / 2;
		for (int i = 0; i < ARMOR_SLOTS.length; i++) {
			ItemStack stack = p.getItemBySlot(ARMOR_SLOTS[i]);
			int cellX = rowStart + i * CELL;
			if (stack.isEmpty()) {
				continue;
			}

			graphics.renderItem(stack, cellX + 3, top + 14);

			String pct;
			int pctColor = 0xFFFFFFFF;
			if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
				int left_ = stack.getMaxDamage() - stack.getDamageValue();
				int percent = Math.round(100f * left_ / stack.getMaxDamage());
				pct = percent + "%";
				if (percent > 60) {
					pctColor = 0xFF55FF55;
				} else if (percent > 30) {
					pctColor = 0xFFFFFF55;
				} else {
					pctColor = 0xFFFF5555;
				}
			} else {
				pct = "--";
			}
			int pctWidth = mc.font.width(pct);
			graphics.drawString(mc.font, pct, cellX + (CELL - pctWidth) / 2, top + 32, pctColor);
		}
	}
}
