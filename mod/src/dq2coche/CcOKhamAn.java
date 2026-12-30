package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/** Ô khảm ấn: hạ tinh nhuệ có cơ hội nhặt ấn; khảm vào ô của vũ khí để đòn đánh nảy, xuyên hoặc hút máu; tháo ra tốn cấp kinh nghiệm. */
public final class CcOKhamAn implements CoChe {
	static final List<String> AN = List.of("nay", "xuyen", "hut");
	private static final List<String> TEN = List.of("Ấn Nảy", "Ấn Xuyên", "Ấn Hút Máu");
	private static final List<String> TAC = List.of("đòn đánh nảy sang con đứng gần", "đòn đánh xuyên tới con đứng sau", "đòn đánh hồi một ít máu");

	/** Số ô của một món: từ phẩm 7 được hai ô. */
	static int soO(int bac) { return bac >= 7 ? 2 : 1; }
	static List<String> doc(String cu) { return Arrays.stream(cu.split(",")).filter(AN::contains).distinct().toList(); }
	static String go(String cu, String an) { return String.join(",", doc(cu).stream().filter(x -> !x.equals(an)).toList()); }

	/** Chuỗi ấn mới sau khi khảm; null khi ấn lạ, đã có hoặc hết ô. */
	static @Nullable String kham(String cu, String an, int soO) {
		List<String> ds = new ArrayList<>(doc(cu));
		if (!AN.contains(an) || ds.contains(an) || ds.size() >= soO) return null;
		ds.add(an);
		return String.join(",", ds);
	}

	/** (x, z) có nằm sau mục tiêu (ex, ez) theo hướng đánh từ (px, pz), không quá xa và lệch ngang không quá 1,2 khối. */
	static boolean phiaSau(double px, double pz, double ex, double ez, double x, double z, double xa) {
		double dx = ex - px, dz = ez - pz, dai = Math.max(1e-4, Math.hypot(dx, dz));
		double toi = ((x - ex) * dx + (z - ez) * dz) / dai, ngang = Math.abs((x - ex) * dz - (z - ez) * dx) / dai;
		return toi > 0 && toi <= xa && ngang <= 1.2;
	}

	/** Máu hồi của ấn hút: theo máu mục tiêu mất thật, chưa đo được (âm) thì theo số trước giáp st; không quá tran. */
	static double hutMau(double st, double mat, double phan, double tran) { return Math.max(0, Math.min(tran, (mat < 0 ? st : mat) * phan)); }

	@Override
	public void mo(KhungCoChe k) {
		double tiLe = k.so("ti_le", 0.15), nay = k.so("nay", 0.4), xuyen = k.so("xuyen", 0.5), hut = k.so("hut", 0.08), hutDa = k.so("hut_toi_da", 2);
		int chac = k.nguyen("chac", 10), tran = k.nguyen("tran_gio", 4), phi = k.nguyen("phi_cap", 3);
		String truot = k.khoa("truot"), nhat = k.khoa("nhat");
		k.haQuai((p, e, nguon) -> {
			if (Guc.dangGuc(p) || e.entityTags().stream().noneMatch(t -> t.startsWith("dqquai.hang.tinhnhue") || t.startsWith("dqquai.hang.hungthan"))) return;
			long lan = HoSo.docSo(p, truot);
			boolean trung = Mon2.trung(p.getRandom().nextDouble(), tiLe, lan, chac) && k.tranGio(p, "roi", 1, tran) > 0;
			HoSo.ghiSo(p, truot, trung ? 0 : lan + 1);
			if (!trung) return;
			int i = (int) (HoSo.congSo(p, nhat, 1) % AN.size()); // xoay vòng ba ấn
			HoSo.congSo(p, k.khoa("an." + AN.get(i)), 1);
			k.nhanh(p, "Nhặt được " + TEN.get(i) + ". Khảm trong Sổ Thắp Đêm.", ChatFormatting.LIGHT_PURPLE);
		});
		k.danhTrung((p, e, s, st) -> {
			if (s.getDirectEntity() != p || s.is(DamageTypes.THORNS) || !(st > 0) || !GayDon.duoc(p, e) || Guc.dangGuc(p)) return; // đánh vật nuôi không kích ấn
			for (String an : doc(docAn(p.getMainHandItem()))) {
				if (!k.hoi(p, an, 20)) continue;
				if (an.equals("hut")) p.heal((float) hutMau(st, Nhip2.vuaMat(e), hut, hutDa));
				else p.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(4), x -> x != e && GayDon.duoc(p, x)
						&& (an.equals("nay") || phiaSau(p.getX(), p.getZ(), e.getX(), e.getZ(), x.getX(), x.getZ(), 4)))
					.stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(e))).ifPresent(doi -> {
						if (GayDon.don(p, doi, st * (an.equals("nay") ? nay : xuyen))) p.level().sendParticles(ParticleTypes.CRIT, doi.getX(), doi.getY(0.6), doi.getZ(), 12, 0.2, 0.3, 0.2, 0.2);
					});
			}
		});
		k.trang("minecraft:amethyst_shard", (p, man) -> {
			ItemStack mon = p.getMainHandItem();
			var gan = doc(docAn(mon));
			man.them(Khoi.dong(!laVuKhi(mon) ? "Cầm vũ khí cận chiến ở tay chính để khảm hoặc tháo ấn." : "Món đang cầm dùng " + gan.size() + "/" + soO(Mon2.bac(mon)) + " ô. Tháo một ấn tốn " + phi + " cấp kinh nghiệm."));
			for (int i = 0; i < AN.size(); i++) {
				Khoi the = Khoi.the(TEN.get(i) + " (đang có " + HoSo.docSo(p, k.khoa("an." + AN.get(i))) + "): " + TAC.get(i) + ".");
				boolean daKham = gan.contains(AN.get(i)), duCap = p.hasInfiniteMaterials() || p.experienceLevel >= phi;
				if (laVuKhi(mon) && daKham) the.nut(new Nut("thao:" + AN.get(i), duCap ? "Tháo" : "Tháo (cần " + phi + " cấp)", !duCap));
				else if (laVuKhi(mon) && gan.size() < soO(Mon2.bac(mon)) && HoSo.docSo(p, k.khoa("an." + AN.get(i))) > 0) the.nut("kham:" + AN.get(i), "Khảm");
				man.them(the);
			}
			man.them(Khoi.dong("Ấn rơi từ quái tinh nhuệ và hung thần. Món từ phẩm 7 có hai ô."));
		}, (p, nut) -> bam(k, p, nut, phi));
	}

	/** Nút trên trang: "kham:ấn" hoặc "thao:ấn". */
	private static void bam(KhungCoChe k, ServerPlayer p, String nut, int phi) {
		String[] x = nut.split(":");
		ItemStack mon = p.getMainHandItem();
		if (x.length != 2 || !AN.contains(x[1]) || !laVuKhi(mon) || Guc.dangGuc(p)) return; // không tin mã nút
		String cu = docAn(mon), kho = k.khoa("an." + x[1]), moi = kham(cu, x[1], soO(Mon2.bac(mon)));
		if (x[0].equals("kham") && moi != null && HoSo.docSo(p, kho) > 0) {
			HoSo.congSo(p, kho, -1);
			ghiAn(mon, moi);
		} else if (x[0].equals("thao") && doc(cu).contains(x[1]) && (p.hasInfiniteMaterials() || p.experienceLevel >= phi)) {
			if (!p.hasInfiniteMaterials()) p.giveExperienceLevels(-phi);
			ghiAn(mon, go(cu, x[1]));
			HoSo.congSo(p, kho, 1);
		} else k.nhanh(p, "Chưa làm được: khảm cần còn ấn và còn ô, tháo cần " + phi + " cấp kinh nghiệm.", ChatFormatting.RED);
		k.moTrang(p);
	}

	// cung, nỏ của vai không đánh trực tiếp nên ấn không bao giờ chạy
	private static boolean laVuKhi(ItemStack s) { return !s.isEmpty() && !s.is(Items.BOW) && !s.is(Items.CROSSBOW) && (!Mon2.vai(s).isEmpty() || s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SPEARS) || s.is(Items.TRIDENT) || s.is(Items.MACE)); }
	private static String docAn(ItemStack s) { return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("dq2an", ""); }
	private static void ghiAn(ItemStack s, String an) { CustomData.update(DataComponents.CUSTOM_DATA, s, t -> { if (an.isEmpty()) t.remove("dq2an"); else t.putString("dq2an", an); }); }
}
