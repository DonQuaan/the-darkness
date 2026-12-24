package dqquai;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Người giả cho bộ tự kiểm: nhận sát thương, mặc đồ có tác dụng thật. */
final class NguoiThu extends FakePlayer {
	private static final EquipmentSlot[] O = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};
	/** Trong trận đấu thử: chết thì chỉ ghi lại. */
	boolean chiGhi;
	boolean thua;
	/** Các dòng chat gửi cho người giả. */
	final List<Component> tin = new ArrayList<>();

	NguoiThu(ServerLevel w, Vec3 o) {
		this(w, o, UUID.randomUUID());
	}

	/** Minecraft giữ bảng thành tựu của mọi UUID từng gặp tới lúc tắt server, nên chỗ nào tạo hàng trăm người thì phải dùng lại UUID. */
	NguoiThu(ServerLevel w, Vec3 o, UUID id) {
		super(w, new GameProfile(id, "TuKiem"));
		setPos(o);
		attackStrengthTicker = 1000;
	}

	/** Tay phải, mũ, áo, quần, giày, tay trái. */
	void mac(ItemStack... d) {
		for (int i = 0; i < d.length; i++) {
			EquipmentSlot o = O[i];
			setItemSlot(o, d[i]);
			d[i].forEachModifier(o, (a, m) -> { // người giả không có tick nên tự gắn chỉ số của đồ
				var x = getAttribute(a);
				if (x != null) x.addOrUpdateTransientModifier(m);
			});
		}
	}

	/** Đòn kế tiếp đủ lực. */
	void sanDanh() {
		attackStrengthTicker = 1000;
	}

	/** Phần của tick mà một trận đánh cần. */
	void nhip() {
		attackStrengthTicker++;
		if (damageCooldownTime > 0) damageCooldownTime--;
	}

	@Override
	public void sendSystemMessage(Component c) {
		tin.add(c);
	}

	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		return false;
	}

	@Override
	public void die(DamageSource s) {
		if (chiGhi) thua = true;
		else super.die(s);
	}
}
