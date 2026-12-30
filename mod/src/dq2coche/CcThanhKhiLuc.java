package dq2coche;

import dq2nen.*;
import dqchung.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.BossEvent.*;

/** Thanh Khí Lực: nhảy chém, lướt và đỡ khiên cùng tiêu một thanh tự hồi; cạn thì đòn yếu, không lướt được, khiên bị đánh bật. */
public final class CcThanhKhiLuc implements CoChe {
	private static CcThanhKhiLuc dang;
	private KhungCoChe k;
	private double toiDa, moiGiay, nang, luot, giaDo, them, can, luc;
	private int tre, vo;

	@Override
	public void mo(KhungCoChe khung) {
		k = khung; dang = this; toiDa = k.so("toiDa", 100); moiGiay = k.so("moiGiay", 12); tre = k.nguyen("tre", 20); nang = k.so("nang", 20); them = k.so("them", 1.15);
		can = k.so("can", 0.8); luot = k.so("luot", 25); luc = k.so("luc", 1.1); giaDo = k.so("do", 15); vo = k.nguyen("vo", 40);
		k.lopDon(d -> {
			ServerPlayer p = d.nguoi();
			boolean roi = p.fallDistance > 0 && !p.onGround() && !p.isSprinting() && !p.isInWater() && !p.onClimbable() && !p.isPassenger(); // nhảy chém
			return donTay(d) && roi ? heNang(p) : 1;
		});
		k.biDanh((p, e, s, st) -> {
			if (!daDo(p.isBlocking(), st) || tieu(p, giaDo)) return;
			dat(p, 0);
			p.getCooldowns().addCooldown(p.getUseItem(), vo); p.stopUsingItem();
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1f, 1f);
			k.nhanh(p, "Cạn khí, khiên bị đánh bật. Né ra chờ khí hồi.", ChatFormatting.RED);
		});
		k.dungMon((p, tay, mon) -> {
			if (tay != InteractionHand.MAIN_HAND || !p.isSprinting() || p.isPassenger() || p.isFallFlying() || Guc.dangGuc(p) || k.conHoi(p, "luot") > 0) return InteractionResult.PASS;
			if (!(mon.is(ItemTags.SWORDS) || mon.is(ItemTags.AXES)) || p.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS)) return InteractionResult.PASS;
			if (!tieu(p, luot)) { k.nhanh(p, "Chưa đủ khí để lướt.", ChatFormatting.RED); return InteractionResult.PASS; }
			k.hoi(p, "luot", 20); // hướng lấy theo thân người, nên nhìn thẳng lên hay xuống vẫn lướt tới trước
			var huong = net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot()).scale(luc).add(0, 0.25, 0);
			p.setDeltaMovement(huong); p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), huong));
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.7f, 1f);
			return InteractionResult.SUCCESS;
		});
		k.moiNguoi(10, p -> { if (p.isBlocking()) dat(p, khi(p)); ve(p, khi(p)); }); // đang giơ khiên thì khí không hồi
		k.trang("minecraft:feather", (p, man) -> man.them(Khoi.thanh("Khí " + (int) khi(p) + "/" + (int) toiDa, khi(p) / toiDa))
			.them(Khoi.muc("Nhảy chém tốn " + (int) nang + " khí và đau hơn; cạn khí thì đòn này yếu đi."))
			.them(Khoi.muc("Đang chạy, cầm kiếm hoặc rìu, bấm chuột phải để lướt (" + (int) luot + " khí). Tay phụ có khiên thì vẫn là giơ khiên."))
			.them(Khoi.muc("Mỗi đòn đỡ bằng khiên tốn " + (int) giaDo + " khí; cạn thì khiên bị đánh bật.")), (p, nut) -> {});
	}

	/** Nhát đánh tay của chính người này: không phải chiêu, tên bắn hay gai giáp phản lại. */
	static boolean donTay(LopDon.Don d) { return d.nguoiDanh() && !d.tuChieu() && d.nguon().getDirectEntity() == d.nguoi() && !d.nguon().is(net.minecraft.world.damagesource.DamageTypes.THORNS); }
	/** Đòn bị khiên chặn thật: đang giơ khiên mà không mất gì. Đòn lọt (sau lưng, phép) không tính. */
	static boolean daDo(boolean dangGio, float st) { return dangGio && st <= 0; }
	/** Còn đủ khí cho gia không (chưa tiêu); Thanh Khí Lực đang tắt thì luôn đủ. */
	static boolean con(ServerPlayer p, double gia) { return dang == null || !dang.k.bat() || dang.khi(p) >= gia; }
	/** Cơ chế khác trong gói xin khí: được (hoặc Thanh Khí Lực đang tắt) thì true. */
	static boolean xin(ServerPlayer p, double gia) { return dang == null || !dang.k.bat() || dang.tieu(p, gia); }
	/** Khí sau qua tick kể từ lần tiêu cuối: nghỉ tre tick rồi hồi moiGiay mỗi giây, không quá toiDa. */
	static double hoiKhi(double khi, int qua, int tre, double moiGiay, double toiDa) { return Math.min(toiDa, khi + Math.max(0, qua - tre) / 20.0 * moiGiay); }
	/** Khí lúc tiêu cuối, tick tiêu cuối, tick nhảy chém cuối, hệ số của nhát ấy. */
	private double[] trangThai(ServerPlayer p) { return k.nho(p, "khi", () -> new double[] {toiDa, 0, -1, 1}); }
	private double khi(ServerPlayer p) { return hoiKhi(trangThai(p)[0], Nhip2.tick() - (int) trangThai(p)[1], tre, moiGiay, toiDa); }
	private void dat(ServerPlayer p, double v) { trangThai(p)[0] = v; trangThai(p)[1] = Nhip2.tick(); }

	private boolean tieu(ServerPlayer p, double gia) {
		double v = khi(p) - gia; if (v >= 0) { dat(p, v); ve(p, v); }
		return v >= 0;
	}
	private double heNang(ServerPlayer p) {
		double[] s = trangThai(p);
		if ((int) s[2] == Nhip2.tick()) return s[3]; // một nhát chỉ tiêu một lần
		s[2] = Nhip2.tick(); s[3] = tieu(p, nang) ? them : can;
		if (s[3] == can) k.nhanh(p, "Cạn khí, nhát chém yếu đi.", ChatFormatting.RED);
		return s[3];
	}
	/** Thanh chỉ hiện khi chưa đầy; không được vẽ lại (công tắc tắt) thì tự gỡ. */
	private void ve(ServerPlayer p, double v) {
		ServerBossEvent b = k.nho(p, "thanh", () -> new ServerBossEvent(java.util.UUID.randomUUID(), Component.empty(), BossBarColor.GREEN, BossBarOverlay.NOTCHED_10));
		int[] veLuc = k.nho(p, "veLuc", () -> new int[1]);
		b.setName(Component.literal("Khí Lực " + (int) v + "/" + (int) toiDa)); b.setColor(v < luot ? BossBarColor.RED : BossBarColor.GREEN);
		b.setProgress((float) Math.max(0, Math.min(1, v / toiDa)));
		if (v < toiDa) b.addPlayer(p); else b.removeAllPlayers();
		veLuc[0] = Nhip2.tick(); Nhip2.sau(30, () -> { if (Nhip2.tick() - veLuc[0] >= 25) b.removeAllPlayers(); });
	}
}
