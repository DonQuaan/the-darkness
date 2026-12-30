package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Khoi;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;

/** Thương nhân hiếm ghé gần chỗ hồi sinh của một người trong nhóm, bán hàng theo số boss nhóm đã hạ, hết giờ thì đi. */
public final class CcThuongNhanLangThangCo implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		List<JsonObject> hang = Json2.ds(k.o.getAsJsonObject("so"), "hang");
		double tiLe = k.so("ti_le", 0.25);
		int chac = k.nguyen("chac", 5), oLai = k.nguyen("o_lai", 9600);
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			if (duCong.isEmpty() || boss(k).has(ma)) return;
			boss(k).addProperty(ma, 1);
			k.ghi();
			int so = boss(k).size();
			if (banDuoc(hang, so).size() > banDuoc(hang, so - 1).size()) for (ServerPlayer p : s.getPlayerList().getPlayers()) Chu.chat(p, "Nhóm đã hạ " + so + " boss khác nhau, lần ghé sau thương nhân có thêm hàng.", ChatFormatting.GOLD);
		});
		Nhip2.moi(100, s -> donKhach(k, s)); // chạy cả khi công tắc tắt, để người bán không đứng lại quá giờ đã báo
		k.ngayMoi((s, n) -> {
			long nay = s.overworld().getGameTime();
			List<ServerPlayer> ds = s.getPlayerList().getPlayers().stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
			if (ds.isEmpty() || nay < Json2.so(k.soTheGioi(), "het", 0)) return;
			ServerPlayer p = ds.get(s.overworld().getRandom().nextInt(ds.size()));
			int truot = Json2.nguyen(k.soTheGioi(), "truot", 0);
			boolean toi = Mon2.trung(p.getRandom().nextDouble(), tiLe, truot, chac) && ghe(k, p, banDuoc(hang, boss(k).size()), oLai);
			k.soTheGioi().addProperty("truot", toi ? 0 : truot + 1); // chưa có chỗ đứng cũng tính là trượt, lượt chắc chắn vẫn giữ
			k.ghi();
		});
		k.trang("minecraft:lead", (p, man) -> {
			long con = phutCon((long) Json2.so(k.soTheGioi(), "het", 0), p.level().getServer().overworld().getGameTime());
			man.them(Khoi.dong(con > 0 ? "Thương nhân đang ở " + Json2.chu(k.soTheGioi(), "cho", "?") + ", còn khoảng " + con + " phút. Bấm chuột phải vào người đó để mua."
				: "Thương nhân chưa ghé. Mỗi sáng trong game có thể ghé, lâu nhất " + chac + " sáng là tới."));
			int so = boss(k).size();
			man.them(Khoi.dong("Nhóm đã hạ " + so + " boss khác nhau. Hàng đã mở:"));
			for (JsonObject h : banDuoc(hang, so))
				man.them(Khoi.muc(Json2.nguyen(h, "sl", 1) + " x " + Json2.chu(h, "ten", "?") + ", " + Json2.nguyen(h, "gia", 1) + " ngọc, có " + Json2.nguyen(h, "ton", 1) + " phần").mon(Json2.chu(h, "mon", "")));
			hang.stream().mapToInt(h -> Json2.nguyen(h, "boss", 0)).filter(b -> b > so).min().ifPresent(b -> man.them(Khoi.dong("Hạ đủ " + b + " boss khác nhau thì có thêm hàng.")));
		}, (p, nut) -> {});
	}

	/** Hết giờ hoặc công tắc vừa tắt thì cho người bán đi; đang ở khúc chưa nạp thì để lượt sau. */
	private static void donKhach(KhungCoChe k, MinecraftServer s) {
		JsonObject so = k.soTheGioi();
		if (!so.has("ai") || k.bat() && phutCon((long) Json2.so(so, "het", 0), s.overworld().getGameTime()) > 0) return;
		ServerLevel w = s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(Json2.chu(so, "chieu", "minecraft:overworld"))));
		Entity e = w == null ? null : w.getEntity(UUID.fromString(Json2.chu(so, "ai", "")));
		if (e == null) return;
		e.discard();
		so.remove("ai");
		so.remove("het");
		k.ghi();
	}

	/** Đặt người bán cạnh chỗ hồi sinh của p (chưa nạp thì cạnh p, khi p ở thế giới thường); false khi không có chỗ đứng. */
	private static boolean ghe(KhungCoChe k, ServerPlayer p, List<JsonObject> hang, int oLai) {
		var server = p.level().getServer(); var cauHinh = p.getRespawnConfig();
		ServerLevel w = cauHinh == null ? null : server.getLevel(cauHinh.respawnData().dimension());
		boolean coNha = w != null && w.isLoaded(cauHinh.respawnData().pos());
		if (!coNha) w = p.level();
		BlockPos o = !coNha && w != server.overworld() ? null : choDung(w, coNha ? cauHinh.respawnData().pos() : p.blockPosition()); // vắng nhà thì chỉ tìm tới người đang ở thế giới thường
		var nguoiBan = o == null ? null : EntityTypes.WANDERING_TRADER.create(w, EntitySpawnReason.EVENT);
		if (nguoiBan == null) return false;
		nguoiBan.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		nguoiBan.setCustomName(Chu.hien("Thương nhân Thắp Đêm", ChatFormatting.GOLD)); nguoiBan.setCustomNameVisible(true);
		nguoiBan.setPermanentlyInvulnerable(true); nguoiBan.setDespawnDelay(oLai); nguoiBan.setHomeTo(o, 8); // không chết oan, không đi lạc khỏi toạ độ đã báo; hết giờ game tự cho đi
		var quay = nguoiBan.getOffers(); quay.clear();
		for (JsonObject h : hang)
			quay.add(new MerchantOffer(new ItemCost(Items.EMERALD, Json2.nguyen(h, "gia", 1)), new ItemStack(CcGiaThuMuaTheoCung.mon(Json2.chu(h, "mon", "")), Json2.nguyen(h, "sl", 1)),
				Json2.nguyen(h, "ton", 1), 2, 0));
		if (!w.addFreshEntity(nguoiBan)) return false;
		String cho = "(" + o.getX() + ", " + o.getY() + ", " + o.getZ() + ")" + (w.dimension() == net.minecraft.world.level.Level.NETHER ? " dưới Địa Ngục" : "");
		k.soTheGioi().addProperty("het", server.overworld().getGameTime() + oLai); // trong lúc này không gọi người thứ hai
		k.soTheGioi().addProperty("cho", cho);
		k.soTheGioi().addProperty("ai", nguoiBan.getStringUUID());
		k.soTheGioi().addProperty("chieu", w.dimension().identifier().toString());
		for (ServerPlayer q : server.getPlayerList().getPlayers()) Chu.chat(q, "Thương nhân Thắp Đêm ghé chỗ " + p.getGameProfile().name() + " " + cho + ", ở lại " + oLai / 1200 + " phút.", ChatFormatting.GOLD);
		return true;
	}

	/** Ô đứng được gần tam: nền chắc, hai ô trên trống, cách 2 tới 5 ô. */
	private static BlockPos choDung(ServerLevel w, BlockPos tam) {
		for (int r = 2; r <= 5; r++) for (Direction h : Direction.Plane.HORIZONTAL) for (int dy = 2; dy >= -3; dy--) {
			BlockPos o = tam.relative(h, r).above(dy);
			if (w.isLoaded(o) && w.getBlockState(o.below()).isFaceSturdy(w, o.below(), Direction.UP) && w.getBlockState(o).getCollisionShape(w, o).isEmpty()
				&& w.getBlockState(o.above()).getCollisionShape(w, o.above()).isEmpty() && w.getFluidState(o).isEmpty()) return o;
		}
		return null;
	}

	private static JsonObject boss(KhungCoChe k) { return CcGiaThuMuaTheoCung.muc(k, "boss"); }
	static List<JsonObject> banDuoc(List<JsonObject> hang, int soBoss) { return hang.stream().filter(h -> Json2.nguyen(h, "boss", 0) <= soBoss).toList(); }

	/** Số phút còn lại (làm tròn lên) của lượt ghé; 0 khi đã đi. */
	static long phutCon(long het, long nay) { return Math.max(0, (het - nay + 1199) / 1200); }
}
