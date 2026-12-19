package com.vapor.client.combat.mc;

import com.vapor.client.combat.CombatBridge;
import com.vapor.client.combat.ItemKind;
import com.vapor.client.combat.Target;
import com.vapor.client.server.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Minecraft implementation of CombatBridge. This is the only combat file that
 * touches game classes. It only does what the vanilla client does: it never
 * extends reach and attacks through the normal interaction manager.
 */
public final class McCombatBridge implements CombatBridge {
	private final MinecraftClient mc = MinecraftClient.getInstance();
	private final List<Target> scratch = new ArrayList<>();

	private static final class McTarget implements Target {
		final LivingEntity entity;
		final UUID id;
		final String name;
		final boolean player;
		final boolean hostile;
		final double distance;
		final double yawDelta;
		final double pitchDelta;
		final boolean visible;
		final boolean blocking;

		McTarget(ClientPlayerEntity self, LivingEntity e) {
			this.entity = e;
			this.id = e.getUuid();
			this.name = e.getName().getString();
			this.player = e instanceof PlayerEntity;
			this.hostile = e instanceof Monster;
			Vec3d eye = self.getEyePos();
			Box box = e.getBoundingBox();
			double cx = MathHelper.clamp(eye.x, box.minX, box.maxX);
			double cy = MathHelper.clamp(eye.y, box.minY, box.maxY);
			double cz = MathHelper.clamp(eye.z, box.minZ, box.maxZ);
			this.distance = eye.distanceTo(new Vec3d(cx, cy, cz));
			Vec3d aim = box.getCenter();
			double dx = aim.x - eye.x;
			double dy = aim.y - eye.y;
			double dz = aim.z - eye.z;
			double yawTo = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
			double pitchTo = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
			this.yawDelta = MathHelper.wrapDegrees(yawTo - self.getYaw());
			this.pitchDelta = pitchTo - self.getPitch();
			this.visible = self.canSee(e);
			this.blocking = e.isBlocking();
		}

		@Override public UUID id() { return id; }
		@Override public String name() { return name; }
		@Override public boolean isPlayer() { return player; }
		@Override public boolean isHostile() { return hostile; }
		@Override public boolean isAlive() { return entity.isAlive(); }
		@Override public double distance() { return distance; }
		@Override public float health() { return entity.getHealth(); }
		@Override public double yawDelta() { return yawDelta; }
		@Override public double pitchDelta() { return pitchDelta; }
		@Override public boolean visible() { return visible; }
		@Override public boolean blocking() { return blocking; }
	}

	private ClientPlayerEntity player() {
		return mc.player;
	}

	@Override
	public Connection connection() {
		boolean inWorld = mc.world != null && mc.player != null;
		ServerInfo info = mc.getCurrentServerEntry();
		return new Connection(inWorld, mc.isInSingleplayer(), info == null ? null : info.address);
	}

	@Override
	public boolean hasPlayer() {
		return mc.player != null && mc.world != null && mc.interactionManager != null;
	}

	@Override
	public boolean airborne() {
		ClientPlayerEntity p = player();
		return p != null && !p.isOnGround() && !p.isGliding() && !p.isTouchingWater() && !p.isInLava()
			&& !p.isClimbing() && !p.hasVehicle() && !p.getAbilities().flying;
	}

	@Override
	public double fallDistance() {
		ClientPlayerEntity p = player();
		return p == null ? 0.0 : p.fallDistance;
	}

	@Override
	public int selectedSlot() {
		return player().getInventory().getSelectedSlot();
	}

	@Override
	public void selectSlot(int slot) {
		player().getInventory().setSelectedSlot(slot);
	}

	@Override
	public ItemKind kindInSlot(int slot) {
		ItemStack stack = player().getInventory().getStack(slot);
		if (stack.isEmpty()) {
			return ItemKind.EMPTY;
		}
		if (stack.isOf(Items.MACE)) {
			return ItemKind.MACE;
		}
		if (stack.isIn(ItemTags.AXES)) {
			return ItemKind.AXE;
		}
		if (Registries.ITEM.getId(stack.getItem()).getPath().endsWith("_spear")) {
			return ItemKind.SPEAR;
		}
		return ItemKind.OTHER;
	}

	@Override
	public boolean windBurstInSlot(int slot) {
		ItemStack stack = player().getInventory().getStack(slot);
		for (RegistryEntry<Enchantment> entry : stack.getEnchantments().getEnchantments()) {
			if (entry.matchesKey(Enchantments.WIND_BURST)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public float attackCooldown() {
		return player().getAttackCooldownProgress(0.5f);
	}

	@Override
	public double reach() {
		return player().getEntityInteractionRange();
	}

	/** The returned list is reused on the next call; use it immediately. */
	@Override
	public List<Target> nearby(double range) {
		scratch.clear();
		ClientPlayerEntity p = player();
		if (p == null || mc.world == null) {
			return scratch;
		}
		for (LivingEntity e : mc.world.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(range + 1.0),
			x -> x != p && x.isAlive() && !x.isSpectator() && (x instanceof PlayerEntity || x instanceof MobEntity))) {
			scratch.add(new McTarget(p, e));
		}
		return scratch;
	}

	@Override
	public Target find(UUID id, double range) {
		ClientPlayerEntity p = player();
		if (p == null || mc.world == null) {
			return null;
		}
		for (LivingEntity e : mc.world.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(range + 1.0),
			x -> x != p && x.getUuid().equals(id))) {
			return new McTarget(p, e);
		}
		return null;
	}

	@Override
	public void attack(Target target) {
		if (!(target instanceof McTarget t) || !t.entity.isAlive() || mc.interactionManager == null) {
			return;
		}
		ClientPlayerEntity p = player();
		mc.interactionManager.attackEntity(p, t.entity);
		p.swingHand(Hand.MAIN_HAND);
	}

	@Override
	public void rotate(double yaw, double pitch) {
		ClientPlayerEntity p = player();
		p.setYaw(p.getYaw() + (float) yaw);
		p.setPitch(MathHelper.clamp(p.getPitch() + (float) pitch, -90.0f, 90.0f));
	}
}
