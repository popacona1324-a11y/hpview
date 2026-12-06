package com.example.hpview;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Клиентский мод: рисует в левом верхнем углу список игроков рядом с вами
 * с их здоровьем, поглощением и бронёй.
 */
public class HpViewClient implements ClientModInitializer {

	/** Радиус поиска игроков в блоках. */
	private static final double RANGE = 64.0;
	/** Максимум строк в списке. */
	private static final int MAX_ROWS = 10;

	private static final EquipmentSlot[] ARMOR_SLOTS = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	@Override
	public void onInitializeClient() {
		HudRenderCallback.EVENT.register((graphics, tickCounter) -> render(graphics));
	}

	private static void render(GuiGraphics graphics) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui) {
			return;
		}

		// Собираем игроков рядом, кроме себя
		List<AbstractClientPlayer> others = new ArrayList<>();
		for (AbstractClientPlayer p : mc.level.players()) {
			if (p != mc.player && mc.player.distanceTo(p) <= RANGE) {
				others.add(p);
			}
		}
		if (others.isEmpty()) {
			return;
		}
		others.sort(Comparator.comparingDouble(p -> mc.player.distanceTo(p)));

		int x = 6;
		int y = 6;
		int rowHeight = 18;
		int shown = Math.min(others.size(), MAX_ROWS);

		for (int i = 0; i < shown; i++) {
			AbstractClientPlayer p = others.get(i);
			int rowY = y + i * rowHeight;

			float hp = p.getHealth();
			float maxHp = p.getMaxHealth();
			float absorb = p.getAbsorptionAmount();
			int armor = p.getArmorValue();

			String name = p.getName().getString();
			String hpText = Math.round(hp) + "/" + Math.round(maxHp);
			if (absorb > 0) {
				hpText += " +" + Math.round(absorb);
			}
			String text = name + "  HP " + hpText + "  Armor " + armor;

			int textWidth = mc.font.width(text);
			int armorIconsWidth = ARMOR_SLOTS.length * 16;
			int boxWidth = textWidth + armorIconsWidth + 12;

			// Фон строки
			graphics.fill(x - 2, rowY - 1, x + boxWidth, rowY + rowHeight - 1, 0x90000000);

			// Цвет HP: зелёный -> жёлтый -> красный
			float ratio = maxHp > 0 ? hp / maxHp : 0;
			int color;
			if (ratio > 0.6f) {
				color = 0xFF55FF55;
			} else if (ratio > 0.3f) {
				color = 0xFFFFFF55;
			} else {
				color = 0xFFFF5555;
			}

			graphics.drawString(mc.font, text, x, rowY + 4, color);

			// Иконки надетой брони справа от текста
			int iconX = x + textWidth + 6;
			for (EquipmentSlot slot : ARMOR_SLOTS) {
				ItemStack stack = p.getItemBySlot(slot);
				if (!stack.isEmpty()) {
					graphics.renderItem(stack, iconX, rowY);
				}
				iconX += 16;
			}
		}
	}
}
