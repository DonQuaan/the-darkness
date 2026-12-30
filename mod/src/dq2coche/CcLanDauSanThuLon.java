package dq2coche;

import static dq2coche.CcToQuaiLanRong.*;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;

/** Lần dấu săn thú lớn: ba dấu (vết cào, xác mồi, tiếng gọi) dẫn tới một con thú đầu đàn. Đường dấu lưu trong sổ thế giới nên thoát ra không mất. */
public final class CcLanDauSanThuLon implements CoChe {
	static final String DAU = "dq2.coche.dandau";
	static final String[] TEN_DAU = {"vết cào", "xác con mồi", "tiếng gọi", "thú đầu đàn"};
	private static final String[] DOC = {"Vết cào còn mới trên đất. Đi tiếp theo hướng nó để lại.", "Một con mồi bị bỏ dở, thứ làm việc này vừa đi qua.", "Tiếng gọi trầm vọng lại, con đầu đàn ở ngay phía trước."};

	@Override
	public void mo(KhungCoChe k) {
		int tu = k.nguyen("xa_tu", 20), den = k.nguyen("xa_den", 32), chac = k.nguyen("chac", 40), tran = k.nguyen("tran_gio", 2), mau = k.nguyen("mau", 80);
		int tro = k.nguyen("tro", 8), dong = k.nguyen("dong", 2), hiem = k.nguyen("hiem", 5);
		double tiLe = k.so("ti_le", 0.04), manhDon = k.so("manh_don", 1.4);
		k.haQuai((p, e, nguon) -> {
			JsonObject ds = con(k.soTheGioi(), "dau");
			if (e.entityTags().contains(DAU)) {
				String chu = ds.entrySet().stream().filter(x -> e.getStringUUID().equals(Json2.chu(x.getValue().getAsJsonObject(), "con", ""))).map(java.util.Map.Entry::getKey).findFirst().orElse(null);
				if (chu == null) return;
				ds.remove(chu);
				k.ghi();
				thuong(k, p, tran, tro, dong, hiem);
				// bạn đi cùng ra đòn cuối thì người lần dấu đứng gần vẫn được phần của mình
				ServerPlayer q = p.level().getServer().getPlayerList().getPlayer(UUID.fromString(chu));
				if (q != null && q != p && q.level() == e.level() && !Guc.dangGuc(q) && q.distanceToSqr(e) <= 48 * 48) thuong(k, q, tran, tro, dong, hiem);
				return;
			}
			if (!CcXuongGiaCongTheoGio.laDich(e) || ds.has(p.getStringUUID()) || !noiDat(p.level())) return;
			long truot = HoSo.docSo(p, k.khoa("truot"));
			boolean trung = Mon2.trung(p.getRandom().nextDouble(), tiLe, truot, chac);
			HoSo.ghiSo(p, k.khoa("truot"), trung ? 0 : truot + 1);
			if (trung) batDau(k, p, tu, den);
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (!cu.entityTags().contains(DAU) || !theoMa(con(k.soTheGioi(), "dau"), cu.getStringUUID(), moi.getStringUUID())) return;
			giuSuc(cu, moi);
			k.ghi();
		});
		k.moiNguoi(20, p -> {
			JsonObject ds = con(k.soTheGioi(), "dau"), r = ds.getAsJsonObject(p.getStringUUID());
			ServerLevel w = p.level();
			if (r == null || Guc.dangGuc(p) || !noiDat(w) || !Json2.chu(r, "d", "").equals(chieu(w))) return;
			BlockPos o = cho(r);
			int b = r.get("b").getAsInt();
			if (b == 3) {
				Entity thu = w.getEntity(UUID.fromString(Json2.chu(r, "con", "")));
				if (thu != null && thu.isAlive()) { viTri(r, w, thu.blockPosition()); k.ghi(); }
				else if (p.blockPosition().closerThan(o, 32) && daNap(w, o)) { ds.remove(p.getStringUUID()); k.ghi(); Chu.chat(p, "Con đầu đàn đã đi mất, dấu vết nguội rồi.", ChatFormatting.GRAY); return; }
			} else if (Math.hypot(o.getX() + 0.5 - p.getX(), o.getZ() + 0.5 - p.getZ()) <= 4) {
				BlockPos tiep = diemMoi(p, o, tu, den);
				if (b == 2) {
					Mob thu = thaThu(p, tiep, mau, manhDon);
					if (thu == null) { // chỗ sáng đèn hoặc quá chật: dời dấu đi, không để người săn đứng chờ mãi
						viTri(r, w, tiep);
						k.ghi();
						Chu.chat(p, "Con đầu đàn tránh đèn đuốc và chỗ chật. Tiếng gọi đã dời sang chỗ khác.", ChatFormatting.GRAY);
						return;
					}
					r.addProperty("con", thu.getStringUUID());
					tiep = thu.blockPosition();
				}
				Chu.chat(p, DOC[b], ChatFormatting.GOLD);
				viTri(r, w, tiep);
				r.addProperty("b", b + 1);
				k.ghi();
				w.playSound(null, tiep.getX(), tiep.getY(), tiep.getZ(), b == 0 ? SoundEvents.RAVAGER_STEP : SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.5F, 0.8F);
				return;
			} else if (Math.hypot(o.getX() - p.getX(), o.getZ() - p.getZ()) < 48) w.sendParticles(p, ParticleTypes.SOUL, false, false, o.getX() + 0.5, o.getY() + 0.3, o.getZ() + 0.5, 10, 0.4, 0.6, 0.4, 0.01);
			k.nhanh(p, "Lần dấu: " + TEN_DAU[b] + " cách " + chiDuong(p, cho(r)), ChatFormatting.AQUA);
		});
		k.moiNguoi(100, p -> donMoCoi(p, DAU, con(k.soTheGioi(), "dau").entrySet().stream().map(x -> Json2.chu(x.getValue().getAsJsonObject(), "con", "")).collect(java.util.stream.Collectors.toSet())));
		k.trang("minecraft:compass", (p, man) -> {
			JsonObject r = con(k.soTheGioi(), "dau").getAsJsonObject(p.getStringUUID());
			long da = HoSo.docSo(p, k.khoa("da")), h = Math.max(1, hiem);
			man.them(Khoi.dong("Đã săn " + da + " con đầu đàn. Còn " + (h - da % h) + " con nữa thì được kim cương."));
			if (r == null) man.them(Khoi.dong("Bấm nút để tìm dấu, hoặc cứ săn quái rồi sẽ có lúc bắt gặp.")).nut("bat", "Tìm dấu");
			else man.them(Khoi.the("Đang theo " + TEN_DAU[r.get("b").getAsInt()] + (Json2.chu(r, "d", "").equals(chieu(p.level())) ? ", " + chiDuong(p, cho(r)) : " ở chiều khác")).mon("minecraft:compass")).nut("bo", "Bỏ dấu này");
		}, (p, nut) -> {
			JsonObject ds = con(k.soTheGioi(), "dau"), r = ds.getAsJsonObject(p.getStringUUID());
			if (nut.equals("bat") && r == null) {
				if (!noiDat(p.level())) Chu.chat(p, "Chỗ này đang không có quái nên không tìm được dấu.", ChatFormatting.GRAY);
				else if (k.hoi(p, "bat", 200)) batDau(k, p, tu, den);
				else Chu.chat(p, "Vừa tìm xong, đợi vài giây rồi bấm lại.", ChatFormatting.GRAY);
			}
			if (nut.equals("bo") && r != null) {
				if (r.has("con") && p.level().getEntity(UUID.fromString(r.get("con").getAsString())) instanceof Mob m && m.entityTags().contains(DAU)) m.discard();
				ds.remove(p.getStringUUID());
				k.ghi();
			}
			k.moTrang(p);
		});
	}

	private static void thuong(KhungCoChe k, ServerPlayer p, int tran, int tro, int dong, int hiem) {
		if (k.tranGio(p, "san", 1, tran) == 0) { Chu.chat(p, "Con đầu đàn đã ngã. Giờ chơi này bạn đã nhận đủ " + tran + " lần thưởng săn.", ChatFormatting.GRAY); return; }
		long n = HoSo.congSo(p, k.khoa("da"), 1);
		k.qua(p, "nl:tro_canh", tro);
		k.qua(p, "nl:dong_an", dong);
		if (n % Math.max(1, hiem) == 0) k.qua(p, "minecraft:diamond", 2);
	}

	private static void batDau(KhungCoChe k, ServerPlayer p, int tu, int den) {
		BlockPos o = diemMoi(p, p.blockPosition(), tu, den);
		JsonObject r = viTri(new JsonObject(), p.level(), o);
		r.addProperty("b", 0);
		con(k.soTheGioi(), "dau").add(p.getStringUUID(), r);
		k.ghi();
		Chu.chat(p, "Bạn bắt gặp dấu của một con thú lớn. Vết cào đầu tiên cách " + chiDuong(p, o) + ".", ChatFormatting.GOLD);
	}

	private static BlockPos diemMoi(ServerPlayer p, BlockPos goc, int tu, int den) {
		BlockPos cho = choDung(p.level(), goc, tu, den, p.getRandom());
		if (cho != null) return cho;
		int[] q = diemTiep(goc.getX(), goc.getZ(), p.getRandom().nextDouble() * Math.PI * 2, tu);
		return new BlockPos(q[0], p.getBlockY(), q[1]);
	}

	private static Mob thaThu(ServerPlayer p, BlockPos gan, int mau, double manhDon) {
		ServerLevel w = p.level();
		BlockPos cho = choDung(w, gan, 0, 6, p.getRandom());
		if (cho == null) cho = choDung(w, p.blockPosition(), 8, 14, p.getRandom());
		if (cho == null && w.getBrightness(LightLayer.BLOCK, p.blockPosition()) == 0) cho = p.blockPosition(); // giữa biển hay trên không: thú hiện ngay chỗ người đứng
		if (cho == null) return null;
		String vung = Vung.cua(w, cho);
		Mob m = sinh(w, loaiThu(vung), cho, DAU, 1, 1.6);
		if (m == null) return null;
		if (m instanceof Drowned) { // đội mũ để khỏi cháy nắng trên bờ
			m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.TURTLE_HELMET));
			m.setDropChance(EquipmentSlot.HEAD, 0);
		}
		dat(m, "Thú Đầu Đàn " + Vung.ten(vung), mau);
		var don = m.getAttribute(Attributes.ATTACK_DAMAGE);
		if (don != null) don.setBaseValue(don.getBaseValue() * manhDon);
		m.setTarget(p);
		return m;
	}

	// ---------- phần thuần ----------
	static int[] diemTiep(int x, int z, double goc, int xa) { return new int[] {x + (int) Math.round(Math.cos(goc) * xa), z + (int) Math.round(Math.sin(goc) * xa)}; }

	/** Thú đổi dạng thì mang mã mới: dấu nào đang trỏ tới con cũ thì trỏ sang con mới. Trả false khi không dấu nào trỏ tới nó. */
	static boolean theoMa(JsonObject dau, String cu, String moi) {
		for (var e : dau.entrySet()) if (cu.equals(Json2.chu(e.getValue().getAsJsonObject(), "con", ""))) { e.getValue().getAsJsonObject().addProperty("con", moi); return true; }
		return false;
	}
	/** Con đầu đàn theo vùng; chọn loài không cháy dưới nắng. */
	static String loaiThu(String vung) {
		return "minecraft:" + switch (vung) {
			case "rung_dam", "long_dat" -> "spider"; case "nui_bang", "phe_tich", "san_chuong" -> "vindicator"; case "bien_sau", "bai_trieu" -> "drowned";
			case "nether" -> "wither_skeleton"; case "the_end" -> "enderman"; default -> "husk";
		};
	}
}
