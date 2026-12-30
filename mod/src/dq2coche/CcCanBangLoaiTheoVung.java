package dq2coche;

import static dq2coche.CcToQuaiLanRong.*;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Khoi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raider;

/** Cân bằng loài theo vùng: săn một loài quá nhiều ở một bãi thì loài ấy bỏ đi dần và thiên địch của nó kéo tới. Để bãi nghỉ thì hồi. */
public final class CcCanBangLoaiTheoVung implements CoChe {
	static final String XET = "dq2.coche.xet", DICH = "dq2.coche.dich";

	@Override
	public void mo(KhungCoChe k) {
		int canh = k.nguyen("o", 128), nguong = k.nguyen("nguong", 12), hoi = k.nguyen("hoi", 3), dichToi = k.nguyen("dich_toi", 3);
		int tran = k.nguyen("tran_gio", 6), tro = k.nguyen("tro", 3);
		double thua = k.so("thua", 0.6), thay = k.so("thay", 0.4);
		demPhut(k);
		k.moiNhip(1200, s -> { if (con(k.soTheGioi(), "bai").keySet().removeIf(b -> diem(k, b, hoi) == 0)) k.ghi(); }); // bãi đã hồi hẳn thì bỏ khỏi sổ
		k.haQuai((p, e, nguon) -> {
			if (e.entityTags().contains(DICH) && k.tranGio(p, "dich", 1, tran) > 0) k.qua(p, "nl:tro_canh", tro);
			if (!(e instanceof Mob) || !(e instanceof Enemy) || cuaHeKhac(e.entityTags())) return;
			String loai = loai(e), bai = khoaO(chieu((net.minecraft.server.level.ServerLevel) e.level()), e.getBlockX(), e.getBlockZ(), canh) + "|" + loai;
			int cu = diem(k, bai, hoi), moi = Math.min(nguong * 2, cu + 1);
			JsonObject r = new JsonObject();
			r.addProperty("diem", moi);
			r.addProperty("luc", cu == 0 ? phut(k) : mocMoi(con(k.soTheGioi(), "bai").getAsJsonObject(bai).get("luc").getAsLong(), phut(k), hoi));
			con(k.soTheGioi(), "bai").add(bai, r);
			k.ghi();
			if (cu < nguong && moi >= nguong) Chu.chat(p, "Bạn săn " + ten(loai) + " quá nhiều ở bãi này: chúng sẽ thưa dần và " + ten(thienDich(loai, cungVung(loai))) + " kéo tới. Đổi bãi, hoặc để bãi nghỉ.", ChatFormatting.GOLD);
		});
		k.moiNguoi(40, p -> {
			var w = p.level();
			if (!noiDat(w)) return;
			for (Mob m : w.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> m.isAlive() && m instanceof Enemy && !(m instanceof Raider) && m.distanceToSqr(p) > 64)) {
				// chỉ con game vốn tự dọn khi ở xa mới được bỏ đi: chừa quái công trình, quái có hạng, con giữ đồ hay đang cưỡi
				if (m.entityTags().contains(XET) || cuaHeKhac(m.entityTags()) || m.entityTags().stream().anyMatch(t -> t.startsWith("dqquai.")) || m.isPersistenceRequired() || m.requiresCustomPersistence() || !m.removeWhenFarAway(1e9)
					|| coTenRieng(m) || m.isVehicle() || m.getType() == EntityTypes.ZOMBIE_VILLAGER || m.getMaxHealth() >= 100 || m.getLastHurtByMob() != null) continue;
				String loai = loai(m);
				if (diem(k, khoaO(chieu(w), m.getBlockX(), m.getBlockZ(), canh) + "|" + loai, hoi) < nguong) continue;
				m.addTag(XET); // mỗi con chỉ tung một lần
				if (p.getRandom().nextDouble() >= thua) continue;
				w.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.5, m.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
				var cho = m.blockPosition();
				m.discard();
				k.nhanh(p, ten(loai) + " ở bãi này đang thưa, một con vừa bỏ đi.", ChatFormatting.GRAY);
				if (p.getRandom().nextDouble() >= thay || w.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), x -> x.isAlive() && x.entityTags().contains(DICH)).size() >= dichToi) continue;
				String dich = thienDich(loai, cungVung(loai));
				Mob moi = dich.startsWith("minecraft:") ? null : Noi.quai.goi(dich, w, net.minecraft.world.phys.Vec3.atBottomCenterOf(cho), null);
				if (moi != null) moi.addTag(DICH);
				else sinh(w, dich.startsWith("minecraft:") ? dich : "minecraft:husk", cho, DICH, 1.25, 1);
			}
		});
		k.trang("minecraft:wheat", (p, man) -> {
			String dau = khoaO(chieu(p.level()), p.getBlockX(), p.getBlockZ(), canh) + "|";
			man.them(Khoi.dong("Bãi này: hạ đủ " + nguong + " con một loài thì loài đó thưa. Cứ " + hoi + " phút chơi hồi lại một con."));
			for (String bai : con(k.soTheGioi(), "bai").keySet()) {
				int d = bai.startsWith(dau) ? diem(k, bai, hoi) : 0;
				if (d == 0) continue;
				String loai = bai.substring(dau.length());
				man.them(Khoi.thanh(ten(loai) + " " + d + "/" + nguong + (d >= nguong ? ", đang thưa, thiên địch " + ten(thienDich(loai, cungVung(loai))) : ""), (double) d / nguong).mau(d >= nguong ? "red" : "green"));
			}
		}, (p, nut) -> {});
	}

	private static int diem(KhungCoChe k, String bai, int hoi) {
		JsonObject r = con(k.soTheGioi(), "bai").getAsJsonObject(bai);
		return r == null ? 0 : conLai(r.get("diem").getAsInt(), phut(k) - r.get("luc").getAsLong(), hoi);
	}

	private static String loai(Entity e) {
		String ma = Noi.quai.ma(e);
		return ma.isEmpty() ? EntityType.getKey(e.getType()).toString() : ma;
	}

	/** Các loài thù địch cùng vùng với một loài 2.0, xếp theo mã; loài gốc thì rỗng. */
	private static List<String> cungVung(String loai) {
		JsonObject o = loai.startsWith("minecraft:") ? null : Kho2.mot("quai", loai);
		if (o == null) return List.of();
		return Kho2.tatCa("quai").entrySet().stream().filter(e -> Json2.chu(o, "vung", "").equals(Json2.chu(e.getValue(), "vung", "")) && "thu_dich".equals(Json2.chu(e.getValue(), "loai", ""))).map(Map.Entry::getKey).toList();
	}

	// ---------- phần thuần ----------
	static int conLai(int diem, long qua, int hoi) { return (int) Math.max(0, diem - Math.max(0, qua) / Math.max(1, hoi)); }
	/** Mốc tính hồi giữ lại phần phút lẻ, để săn lai rai không chặn việc hồi. */
	static long mocMoi(long luc, long nay, int hoi) { return nay - Math.max(0, nay - luc) % Math.max(1, hoi); }
	/** Thẻ mà quái mọc tự nhiên vẫn mang: loài, nết, đột biến, canh chỗ, đã tách, hạng. */
	private static final List<String> THE_THUONG = List.of("dq2.quai.", "dq2.net.", "dq2.db.", "dq2.canh.", "dqquai.hang.", "dqquai.roi.");
	/**
	 * Thẻ mà mod ngoài gắn đại trà lên cả quái mọc tự nhiên: Fighting Styles (mọi thực thể, mỗi 2 giây), Collective (con vừa vào thế giới).
	 * Tính cả chúng thì không con nào là quái thường nữa.
	 */
	private static final List<String> THE_NGOAI = List.of("svm_fs.", "collective.checked");

	/**
	 * Thẻ lạ (trận, raid, boss, máy, con của cơ chế khác) thì để yên; thẻ thường và thẻ đánh dấu "đã xét" thì không tính. Thẻ lạ của mod ngoài cũng để
	 * yên: lính của boss Elkonia, quái do giáp của người chơi gọi ra đều không tên, không được giữ lại, chỉ có thẻ để nhận ra.
	 */
	static boolean cuaHeKhac(Set<String> the) {
		return the.stream().anyMatch(t -> !t.equals("dq2.db") && !t.equals("dq2.tach") && !t.endsWith(".xet") && THE_THUONG.stream().noneMatch(t::startsWith) && THE_NGOAI.stream().noneMatch(t::startsWith));
	}

	/** Loài 2.0: loài đứng sau nó trong cùng vùng. Loài gốc: bảng cố định để người chơi học được. */
	static String thienDich(String loai, List<String> cung) {
		int i = cung.indexOf(loai);
		if (i >= 0 && cung.size() > 1) return cung.get((i + 1) % cung.size());
		return "minecraft:" + switch (loai) {
			case "minecraft:zombie", "minecraft:husk", "minecraft:drowned", "minecraft:creeper", "minecraft:zombie_villager" -> "spider";
			case "minecraft:enderman" -> "endermite";
			default -> "husk";
		};
	}

	static String ten(String loai) {
		JsonObject o = loai.startsWith("minecraft:") ? null : Kho2.mot("quai", loai);
		if (o != null) return Json2.chu(o, "ten", "loài lạ");
		return switch (loai.substring(loai.indexOf(':') + 1)) {
			case "zombie" -> "Thây Ma"; case "husk" -> "Xác Khô"; case "drowned" -> "Xác Trôi"; case "zombie_villager" -> "Dân Làng Thây Ma"; case "skeleton" -> "Bộ Xương";
			case "stray" -> "Xương Tuyết"; case "bogged" -> "Xương Đầm"; case "wither_skeleton" -> "Xương Khô Đen"; case "creeper" -> "Bọ Nổ"; case "spider" -> "Nhện";
			case "cave_spider" -> "Nhện Hang"; case "enderman" -> "Người Hư Vô"; case "endermite" -> "Mọt Hư Vô"; case "witch" -> "Phù Thuỷ"; case "slime" -> "Nhớt Xanh";
			case "vindicator" -> "Lính Rìu"; case "blaze" -> "Quỷ Lửa"; case "magma_cube" -> "Nhớt Dung Nham"; case "phantom" -> "Bóng Đêm Cánh Rộng";
			case "parched" -> "Xương Khô Cát"; case "silverfish" -> "Bọ Bạc"; case "pillager" -> "Kẻ Cướp"; case "evoker" -> "Pháp Sư Cướp"; case "vex" -> "Tiểu Quỷ";
			case "ravager" -> "Thú Phá Trận"; case "breeze" -> "Quỷ Gió"; case "piglin" -> "Người Lợn"; case "piglin_brute" -> "Người Lợn Hung Tợn"; case "zombified_piglin" -> "Người Lợn Thây Ma";
			case "hoglin" -> "Lợn Lòi Hoả Ngục"; case "zoglin" -> "Lợn Lòi Thây Ma"; case "ghast" -> "Ma Lửa"; case "guardian" -> "Vệ Binh Biển"; case "shulker" -> "Sò Hư Vô";
			case "creaking" -> "Thần Cây"; default -> "quái lạ";
		};
	}
}
