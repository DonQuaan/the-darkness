package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.GayDon;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Bộ đồ cộng hưởng theo vai: thêu dấu vai lên giáp; đủ 2 hay 4 món cùng vai thì chiêu (hoặc đòn nhảy chém) làm thêm một việc. */
public final class CcBoDoCongHuongTheoVai implements CoChe {
	private static final EquipmentSlot[] GIAP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final String[] CHO = {"Mũ", "Áo", "Quần", "Giày"};
	private static final String KHOA = "dq2_dong_vai";
	private static final Map<String, String> VIEC = Map.of(
		"thu", "che chở: được thêm máu tạm (đủ 4 món: cả bạn đứng gần cũng được)",
		"cong", "chém lan: đòn lan sang quái bên cạnh (đủ 4 món: lan tới ba con)",
		"phep", "trói chân: con bị trúng đi chậm (đủ 4 món: cả bầy quanh nó)");

	/** Lối đánh của vai: thủ, công hay phép; rỗng khi không phải mã vai. */
	static String nhom(String vai) {
		return switch (vai) {
			case "hiep_si", "thiet_ve", "trong_tran" -> "thu";
			case "cuong_chien", "anh_sat", "tien_thu", "thuong_ky" -> "cong";
			case "chu_su", "te_tu", "hoa_khi_su", "ngu_linh_su", "phong_an_su" -> "phep";
			default -> "";
		};
	}

	/** Vai có nhiều mảnh nhất trong các mảnh đang mặc (rỗng là mảnh chưa thêu); bằng nhau thì lấy mảnh đứng trước. */
	static String dongNhieuNhat(List<String> manh) {
		String ra = "";
		for (String v : manh) if (!v.isEmpty() && (ra.isEmpty() || dem(manh, v) > dem(manh, ra))) ra = v;
		return ra;
	}

	static int dem(List<String> manh, String vai) {
		return (int) manh.stream().filter(vai::equals).count();
	}

	/** 0 chưa cộng hưởng, 1 đủ mốc nhỏ, 2 đủ mốc lớn. */
	static int capBo(int so, int nho, int lon) {
		return so >= lon ? 2 : so >= nho ? 1 : 0;
	}

	@Override
	public void mo(KhungCoChe k) {
		int phi = k.nguyen("cap_theu", 3), nho = k.nguyen("moc_nho", 2), lon = k.nguyen("moc_lon", 4), hoi = Math.max(40, k.nguyen("hoi", 200));
		double lan = k.so("lan", 0.4);
		k.danhTrung((p, e, s, st) -> {
			if (s.getDirectEntity() == p && !s.is(DamageTypes.THORNS) && p.fallDistance > 0 &&!p.onGround() && !p.onClimbable() && !p.isInWater()) kich(k, p, e, nho, lon, hoi, lan);
		});
		k.lopDon(d -> {
			if (d.nguoiDanh() && d.tuChieu() && k.conHoi(d.nguoi(), "kich") == 0) k.sau(1, () -> kich(k, d.nguoi(), d.doi(), nho, lon, hoi, lan));
			return 1;
		});
		k.trang("minecraft:iron_chestplate", (p, man) -> {
			String vai = vaiDangCam(p);
			man.them(Khoi.dong("Đủ " + nho + " hoặc " + lon + " món giáp cùng dấu vai thì chiêu của vai, hoặc đòn nhảy chém, làm thêm một việc."));
			for (int i = 0; i < GIAP.length; i++) {
				ItemStack s = p.getItemBySlot(GIAP[i]);
				String dau = dauVai(s);
				Khoi muc = Khoi.muc(CHO[i] + ": " + (s.isEmpty() ? "đang trống" : Mon2.ten(s) + (dau.isEmpty() ? ", chưa thêu" : ", dấu " + ten(dau))));
				if (!s.isEmpty() && !vai.isEmpty() && !vai.equals(dau)) muc.nut("theu:" + i, "Thêu " + ten(vai) + " (" + phi + " cấp)");
				man.them(muc);
			}
			if (vai.isEmpty()) man.them(Khoi.dong("Nhập một vai hoặc cầm vũ khí của vai rồi mở lại trang để thêu dấu.").mau("gray"));
			else if (!nhom(vai).isEmpty()) man.them(Khoi.dong("Bộ " + ten(vai) + " khi cộng hưởng sẽ " + VIEC.get(nhom(vai)) + "."));
			List<String> manh = manh(p);
			String bo = dongNhieuNhat(manh);
			int cap = capBo(dem(manh, bo), nho, lon);
			if (cap > 0 && !nhom(bo).isEmpty()) man.them(Khoi.dong("Đang cộng hưởng " + ten(bo) + " " + dem(manh, bo) + " món: " + VIEC.get(nhom(bo)) + ".").mau("gold"));
		}, (p, nut) -> {
			if (nut.startsWith("theu:")) theu(p, nut.substring(5), phi);
			k.moTrang(p);
		});
	}

	private static void theu(ServerPlayer p, String o, int phi) {
		int i = "0123".indexOf(o);
		String vai = vaiDangCam(p);
		if (o.length() != 1 || i < 0 || nhom(vai).isEmpty() || !p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return;
		ItemStack s = p.getItemBySlot(GIAP[i]);
		if (s.isEmpty() || vai.equals(dauVai(s))) return;
		if (p.experienceLevel < phi) {
			Chu.chat(p, "Cần " + phi + " cấp kinh nghiệm để thêu dấu vai.", ChatFormatting.YELLOW);
			return;
		}
		p.giveExperienceLevels(-phi);
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString(KHOA, vai));
		Chu.chat(p, "Đã thêu dấu " + ten(vai) + " lên " + Mon2.ten(s) + ".", ChatFormatting.GREEN);
	}

	private static void kich(KhungCoChe k, ServerPlayer p, LivingEntity e, int nho, int lon, int hoi, double lan) {
		if (p.isRemoved() || !p.isAlive() || Guc.dangGuc(p) || e.level() != p.level()) return;
		List<String> manh = manh(p);
		String bo = dongNhieuNhat(manh), loi = nhom(bo);
		int cap = capBo(dem(manh, bo), nho, lon);
		if (cap == 0 || loi.isEmpty() || k.conHoi(p, "kich") > 0) return;
		List<? extends LivingEntity> dich = switch (loi) {
			case "thu" -> p.level().players().stream().filter(b -> b == p || cap > 1 && b.isAlive() && !b.isSpectator() && b.distanceToSqr(p) <= 36).toList();
			case "cong" -> quanh(p, e).stream().filter(q -> q != e).limit(cap > 1 ? 3 : 1).toList();
			default -> cap > 1 ? quanh(p, e) : GayDon.duoc(p, e) ? List.of(e) : List.of();
		};
		// không có ai để tác động (con bị trúng chết ngay, không có con bên cạnh) thì giữ lại lượt
		if (dich.isEmpty() || !k.hoi(p, "kich", hoi)) return;
		for (LivingEntity q : dich) switch (loi) {
			case "thu" -> q.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 0));
			case "cong" -> GayDon.don(p, q, GayDon.goc(p) * lan);
			default -> q.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), p);
		}
		p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.0F);
		k.nhanh(p, "Bộ " + ten(bo) + " cộng hưởng!", ChatFormatting.GOLD);
	}

	private static List<LivingEntity> quanh(ServerPlayer p, LivingEntity e) {
		return p.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(3), q -> GayDon.duoc(p, q));
	}

	private static String vaiDangCam(ServerPlayer p) {
		String v = Noi.vai.vai(p);
		return v.isEmpty() ? Mon2.vai(p.getMainHandItem()) : v;
	}

	/** Dấu vai của một mảnh: dấu đã thêu, hoặc vai sẵn có của món 2.0. */
	private static String dauVai(ItemStack s) {
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		String v = d == null ? "" : d.copyTag().getStringOr(KHOA, "");
		return v.isEmpty() && !s.isEmpty() ? Mon2.vai(s) : v;
	}

	private static List<String> manh(ServerPlayer p) {
		return java.util.Arrays.stream(GIAP).map(o -> dauVai(p.getItemBySlot(o))).toList();
	}

	private static String ten(String vai) {
		var o = Kho2.mot("vai", vai);
		return o != null ? Json2.chu(o, "ten", vai) : switch (vai) {
			case "hiep_si" -> "Hiệp Sĩ";
			case "thiet_ve" -> "Thiết Vệ";
			case "tien_thu" -> "Tiễn Thủ";
			case "chu_su" -> "Chú Sư";
			case "te_tu" -> "Tế Tư";
			case "cuong_chien" -> "Cuồng Chiến";
			case "anh_sat" -> "Ảnh Sát";
			case "thuong_ky" -> "Thương Kỵ";
			case "trong_tran" -> "Trọng Trận";
			case "hoa_khi_su" -> "Hoả Khí Sư";
			case "ngu_linh_su" -> "Ngự Linh Sư";
			default -> "Phong Ấn Sư";
		};
	}
}
