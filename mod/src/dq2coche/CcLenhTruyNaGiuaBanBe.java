package dq2coche;

import com.google.gson.*;
import dq2coche.CcKhoiPhucNhaSauTonHai.KhoiNha;
import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ConversionType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;

/** Lệnh truy nã: quái hạ bạn thì bạn treo Tro Canh lên đầu nó; người khác hạ hộ thì nhận, tự mình hạ thì được hoàn lại. */
public final class CcLenhTruyNaGiuaBanBe implements CoChe {
	static final String CHO = "dq2.coche.truyna", TEN = "Kẻ Thù của ";
	record Ke(UUID id, ServerLevel w, String ten, boolean coTen, int x, int z) {}
	private final Map<UUID, Ke> vua = new HashMap<>();
	private final Map<UUID, UUID> guc = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int[] muc = {k.nguyen("muc1", 16), k.nguyen("muc2", 48), k.nguyen("muc3", 96)};
		int toiDa = k.nguyen("toi_da", 3), treoGio = k.nguyen("treo_gio", 4), sanGio = k.nguyen("san_gio", 5);
		// gục rồi mới chết thì lúc chết game đã quên ai đánh: nhớ sẵn con quái lúc người chơi vừa gục
		k.moiNguoi(20, p -> {
			if (!Guc.dangGuc(p)) guc.remove(p.getUUID());
			else if (p.getKillCredit() instanceof Mob m) guc.putIfAbsent(p.getUUID(), m.getUUID());
		});
		k.chet(p -> {
			var ng = p.getLastDamageSource();
			var ai = ng != null && ng.getEntity() instanceof Mob x ? x : p.getKillCredit();
			UUID cu = guc.remove(p.getUUID());
			if (!(ai instanceof Mob) && cu != null && p.level().getEntity(cu) instanceof Mob x) ai = x;
			if (!(ai instanceof Mob m) || !(m instanceof Enemy) || m instanceof Creeper || !m.isAlive() || !Nhip2.duocTinh(m) || !SoTruyNa.laKeThuong(m.entityTags(), m.getMaxHealth()) || NguyenLieu.co(p, "tro_canh") < muc[0]) return;
			// chỉ con vốn tự tan được mà nay do cơ chế này giữ lại mới được dọn về sau
			if (!m.hasCustomName() && !m.isPersistenceRequired() && !m.requiresCustomPersistence() && m.removeWhenFarAway(Double.MAX_VALUE)) m.addTag(CHO);
			m.setPersistenceRequired(); m.setCanPickUpLoot(false);
			String ten = m.getName().getString();
			vua.put(p.getUUID(), new Ke(m.getUUID(), p.level(), ten, m.hasCustomName(), m.getBlockX(), m.getBlockZ()));
			Chu.chat(p, ten + " đã hạ bạn. Mở Sổ Thắp Đêm, trang Lệnh truy nã, để treo thưởng nhờ bạn bè.", ChatFormatting.RED);
		});
		// husk, zombie ngập nước đổi dạng thì mang mã mới, lệnh phải đi theo; slime chết rồi mới tách con thì không
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (kieu.type() != ConversionType.SINGLE) return;
			UUID a = cu.getUUID(), b = moi.getUUID();
			guc.replaceAll((p, x) -> x.equals(a) ? b : x);
			vua.replaceAll((p, x) -> x.id().equals(a) ? new Ke(b, x.w(), x.ten(), x.coTen(), cu.getBlockX(), cu.getBlockZ()) : x);
			if (SoTruyNa.theoMa(KhoiNha.muc(k.soTheGioi(), "lenh"), a.toString(), b.toString())) k.ghi();
		});
		k.haQuai((p, e, nguon) -> {
			vua.values().removeIf(x -> x.id().equals(e.getUUID())); // đã chết thì không treo được nữa
			if (!(KhoiNha.muc(k.soTheGioi(), "lenh").remove(e.getStringUUID()) instanceof JsonObject l)) return;
			k.ghi();
			String chu = l.get("chu").getAsString(), ten = l.get("ten").getAsString(); int so = l.get("so").getAsInt();
			UUID nhan = SoTruyNa.nguoiNhan(p.getUUID(), UUID.fromString(chu), chu.equals(p.getStringUUID()) || k.tranGio(p, "san", 1, sanGio) > 0);
			Qua2.trao(p.level().getServer(), nhan, "nl:tro_canh", 1, so, k.ten());
			if (nhan.equals(p.getUUID()) && !chu.equals(p.getStringUUID())) HoSo.congSo(p, k.khoa("san"), 1);
			Chu.chat(p, chu.equals(p.getStringUUID()) ? "Bạn tự hạ " + ten + " nên được hoàn " + so + " Tro Canh." : nhan.equals(p.getUUID()) ? "Bạn đã hạ " + ten + " và nhận " + so + " Tro Canh." : "Bạn đã nhận đủ thưởng săn trong giờ chơi này, tiền treo trả về người treo.", ChatFormatting.GREEN);
			ServerPlayer q = p.level().getServer().getPlayerList().getPlayer(UUID.fromString(chu));
			if (q != null && q != p) Chu.chat(q, p.getName().getString() + " đã hạ " + ten + " giúp bạn xong lệnh truy nã.", ChatFormatting.GOLD);
		});
		k.moiNguoi(100, p -> {
			JsonObject ds = KhoiNha.muc(k.soTheGioi(), "lenh");
			for (var e : ds.entrySet()) {
				JsonObject l = e.getValue().getAsJsonObject();
				if (p.level().dimension().identifier().toString().equals(l.get("d").getAsString()) && p.level().getEntity(UUID.fromString(e.getKey())) instanceof Mob m && m.isAlive()) {
					if (!m.hasCustomName()) { m.setCustomName(Component.literal(l.get("ten").getAsString())); m.setCustomNameVisible(true); } // treo lúc nó ở xa thì giờ mới đeo tên
					l.addProperty("x", m.getBlockX()); l.addProperty("z", m.getBlockZ()); k.ghi();
				}
			}
			// con được giữ lại mà không còn ai treo hay định treo thì cho tan, kẻo quái đọng mãi trong thế giới
			for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), x -> x.entityTags().contains(CHO)))
				if (!ds.has(m.getStringUUID()) && vua.values().stream().noneMatch(x -> x.id.equals(m.getUUID())) && (!m.hasCustomName() || m.getName().getString().startsWith(TEN))) m.discard();
		});
		k.ra(p -> { vua.remove(p.getUUID()); guc.remove(p.getUUID()); });
		k.dongServer(() -> { vua.clear(); guc.clear(); });
		k.trang("minecraft:crossbow", (p, man) -> {
			man.them(Khoi.dong("Bị quái hạ lúc đang có từ " + muc[0] + " Tro Canh thì treo thưởng lên đầu nó được. Ai hạ hộ thì nhận; tự hạ được hoàn lại. Lệnh bạn đã săn hộ: " + HoSo.docSo(p, k.khoa("san"))));
			Ke ke = vua.get(p.getUUID());
			if (ke != null) {
				Khoi the = Khoi.the("Kẻ vừa hạ bạn: " + ke.ten() + ". Bạn đang có " + NguyenLieu.co(p, "tro_canh") + " Tro Canh.").mon("minecraft:iron_sword");
				for (int i = 0; i < muc.length; i++) the.nut("treo:" + i, "Treo " + muc[i]);
				man.them(the);
			}
			// lệnh của mình xếp trước, để sổ dài vẫn rút lại được
			KhoiNha.muc(k.soTheGioi(), "lenh").entrySet().stream().sorted(Comparator.comparing(e -> !e.getValue().getAsJsonObject().get("chu").getAsString().equals(p.getStringUUID()))).limit(24).forEach(e -> {
				JsonObject l = e.getValue().getAsJsonObject();
				String noi = l.get("d").getAsString().equals(p.level().dimension().identifier().toString()) ? "cách " + (int) Math.hypot(KhoiNha.so(l, "x") - p.getX(), KhoiNha.so(l, "z") - p.getZ()) + " khối về hướng " + SoTruyNa.huong(KhoiNha.so(l, "x") - p.getX(), KhoiNha.so(l, "z") - p.getZ()) : "ở chiều khác";
				Khoi the = Khoi.the(l.get("ten").getAsString() + ": " + l.get("so").getAsInt() + " Tro Canh, " + l.get("nguoi").getAsString() + " treo, " + noi).mon("minecraft:crossbow");
				man.them(l.get("chu").getAsString().equals(p.getStringUUID()) ? the.nut("rut:" + e.getKey(), "Rút lại") : the);
			});
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) { Chu.chat(p, Guc.CHUA_DUNG, ChatFormatting.RED); return; }
			JsonObject ds = KhoiNha.muc(k.soTheGioi(), "lenh");
			if (nut.startsWith("treo:")) {
				int i = nut.length() == 6 ? nut.charAt(5) - '0' : -1;
				if (i >= 0 && i < muc.length) SoTruyNa.treo(k, p, vua, ds, muc[i], toiDa, treoGio);
			} else if (nut.startsWith("rut:") && ds.get(nut.substring(4)) instanceof JsonObject l && l.get("chu").getAsString().equals(p.getStringUUID())) {
				ds.remove(nut.substring(4)); k.ghi();
				k.qua(p, "nl:tro_canh", l.get("so").getAsInt());
			}
			k.moTrang(p);
		});
	}

	/** Treo thưởng và phần tính của lệnh truy nã. */
	static final class SoTruyNa {
		private SoTruyNa() {}
		static void treo(KhungCoChe k, ServerPlayer p, Map<UUID, CcLenhTruyNaGiuaBanBe.Ke> vua, JsonObject ds, int so, int toiDa, int treoGio) {
			CcLenhTruyNaGiuaBanBe.Ke ke = vua.get(p.getUUID());
			// hồi sinh xa chỗ chết thì con quái không còn được nạp: vẫn treo được theo chỗ đã thấy nó
			Entity thay = ke == null ? null : ke.w().getEntity(ke.id());
			Mob m = thay instanceof Mob x && x.isAlive() ? x : null;
			if (ke == null || !conSan(thay != null, m != null, ke.w().hasChunk(ke.x() >> 4, ke.z() >> 4))) { vua.remove(p.getUUID()); Chu.chat(p, "Kẻ đó không còn quanh đây nữa.", ChatFormatting.GRAY); return; }
			String id = ke.id().toString(), ten = m != null && m.hasCustomName() || ke.coTen() ? (m != null ? m.getName().getString() : ke.ten()) : CcLenhTruyNaGiuaBanBe.TEN + p.getName().getString();
			long dang = ds.entrySet().stream().filter(e -> e.getValue().getAsJsonObject().get("chu").getAsString().equals(p.getStringUUID())).count();
			String loi = ds.has(id) ? "Kẻ này đã có người treo thưởng." : dang >= toiDa ? "Bạn đang treo đủ " + toiDa + " lệnh." : NguyenLieu.co(p, "tro_canh") < so ? "Chưa đủ Tro Canh."
				: k.tranGio(p, "treo", 1, treoGio) == 0 ? "Giờ chơi này bạn đã treo đủ lệnh." : "";
			if (!loi.isEmpty() || !NguyenLieu.tru(p, Map.of("tro_canh", (long) so))) { Chu.chat(p, loi, ChatFormatting.GRAY); return; }
			if (m != null && !m.hasCustomName()) { m.setCustomName(Component.literal(ten)); m.setCustomNameVisible(true); }
			JsonObject l = KhoiNha.dau(p);
			l.addProperty("d", ke.w().dimension().identifier().toString()); l.addProperty("x", m == null ? ke.x() : m.getBlockX()); l.addProperty("z", m == null ? ke.z() : m.getBlockZ());
			l.addProperty("chu", p.getStringUUID()); l.addProperty("nguoi", p.getName().getString()); l.addProperty("ten", ten); l.addProperty("so", so);
			ds.add(id, l); k.ghi();
			vua.remove(p.getUUID());
			for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) Chu.chat(q, p.getName().getString() + " treo " + so + " Tro Canh lên đầu " + ten + ".", ChatFormatting.GOLD);
		}
		// ---------- phần thuần ----------
		/** Còn treo được không: thấy nó thì phải còn sống; không thấy thì chỉ tin là còn khi chỗ cuối cùng của nó chưa được nạp. */
		static boolean conSan(boolean thay, boolean song, boolean choDaNap) { return thay ? song : !choDaNap; }
		/** Kẻ đang bị treo thưởng đổi dạng: chuyển lệnh sang mã mới. Trả false khi con cu không bị treo. */
		static boolean theoMa(JsonObject ds, String cu, String moi) {
			if (!(ds.remove(cu) instanceof JsonObject l)) return false;
			ds.add(moi, l);
			return true;
		}
		/** Người được nhận tiền treo: người hạ, trừ khi đã hết lượt trong giờ thì trả về người treo. */
		static UUID nguoiNhan(UUID nguoiHa, UUID nguoiTreo, boolean conLuot) { return nguoiHa.equals(nguoiTreo) || conLuot ? nguoiHa : nguoiTreo; }
		/** Con treo thưởng được. Con từ lồng sinh hay do con khác gọi ra chết không phát tin hạ quái, treo thì người săn không được trả. */
		static boolean laKeThuong(Collection<String> the, double mau) { return mau <= 100 && the.stream().noneMatch(t -> t.equals("quantri.spawner") || t.startsWith("dqboss") || t.startsWith("dqraid") || t.startsWith("dq2raid") || t.startsWith("dqkhu") || t.startsWith("dqlinh") || t.startsWith("dqcosu") || t.startsWith("dqmay") || t.startsWith("dq2.giu") || t.startsWith("dq2.thu") || t.startsWith("dq2.tran")); }
		/** Hướng theo la bàn trong game: bắc là -z, đông là +x. */
		static String huong(double dx, double dz) {
			double d = Math.hypot(dx, dz) * 0.38;
			String dongTay = dx > d ? "đông" : dx < -d ? "tây" : "", bacNam = dz > d ? "nam" : dz < -d ? "bắc" : "";
			return (dongTay + " " + bacNam).trim();
		}
	}
}
