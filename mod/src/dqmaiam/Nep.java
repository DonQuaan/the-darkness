package dqmaiam;

import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.HoSo;
import dqquai.XepHang;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Bốn Nếp. */
public final class Nep {
	enum Loai {
		THU("thu", "Thư Phòng", "Thêm XP khi hạ quái.", "minecraft:bookshelf"),
		KHO("kho", "Kho Chiến Lợi", "Thêm tỉ lệ kim cương và sách từ quái hạng.", "minecraft:chest"),
		XUONG("xuong", "Xưởng", "Đôi lúc dụng cụ không hao độ bền.", "minecraft:anvil"),
		NGU("ngu", "Phòng Ngủ", "Máu hấp thụ, đầy lại khi được yên.", "minecraft:red_bed");

		final String ma, ten, moTa, icon;

		Loai(String ma, String ten, String moTa, String icon) {
			this.ma = ma;
			this.ten = ten;
			this.moTa = moTa;
			this.icon = icon;
		}
	}

	/** Thả XP thêm; bài thử thay được. */
	interface ThaXp {
		void tha(ServerLevel w, Vec3 cho, int xp);
	}

	private static final Identifier MA_HAP_THU = Identifier.fromNamespaceAndPath("the-darkness", "maiam/hap_thu");
	static ThaXp tha = ExperienceOrb::award;
	private static @Nullable ToDoubleFunction<ServerPlayer> heCu;

	private Nep() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			heCu = XepHang.heHiem;
			XepHang.heHiem = p -> 1 + suc(p, Loai.KHO);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (heCu != null) XepHang.heHiem = heCu;
			heCu = null;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (nguon.getEntity() instanceof ServerPlayer p && CongTac.bat("maiam")) xpThem(p, e);
		});
	}

	private static void xpThem(ServerPlayer p, LivingEntity nan) {
		if (!(nan instanceof Mob m) || !(nan instanceof Enemy) || !(m.level() instanceof ServerLevel w)) return;
		for (String t : m.entityTags()) if (t.startsWith("dqboss") || t.equals("quantri.spawner")) return;
		double s = suc(p, Loai.THU);
		if (s <= 0 || !w.getGameRules().get(GameRules.MOB_DROPS)) return;
		double them = m.getExperienceReward(w, p) * s;
		int xp = (int) them + (m.getRandom().nextDouble() < them % 1 ? 1 : 0);
		if (xp > 0) tha.tha(w, m.position(), xp);
	}

	/** Các Nếp đã chọn, theo thứ tự chọn. */
	private static List<Loai> daChon(ServerPlayer p) {
		List<Loai> ds = new ArrayList<>();
		for (String ma : HoSo.docChu(p, "maiam.nep").split(",")) {
			for (Loai l : Loai.values()) if (l.ma.equals(ma) && !ds.contains(l)) ds.add(l);
		}
		return ds;
	}

	static Set<Loai> chon(ServerPlayer p) {
		Set<Loai> ra = EnumSet.noneOf(Loai.class);
		ra.addAll(daChon(p));
		return ra;
	}

	/** Lò nghỉ gần nhất còn đó và lần đo của nó có phòng này. */
	static boolean coPhong(ServerPlayer p, Loai l) {
		SoNha.Lo lo = SoNha.so.lo.get((int) HoSo.docSo(p, "maiam.nghi"));
		return lo != null && lo.do_ != null && lo.do_.phong.contains(l.ma);
	}

	/** Bật hoặc tắt một Nếp; null = được. */
	static @Nullable String doi(ServerPlayer p, Loai l) {
		if (!CongTac.bat("maiam.nep")) return DqMaiAm.CHUA_BAT;
		if (SoNha.so.ngung) return "Sổ Mái Ấm đang hỏng, hệ đang ngưng.";
		if (HoiAm.trongNha.apply(p) == null) return "Chỉ đổi Nếp khi đang ở trong vùng một ngôi nhà.";
		List<Loai> ds = daChon(p);
		if (!ds.remove(l)) {
			if (!coPhong(p, l)) return "Nơi bạn nghỉ gần nhất chưa có " + l.ten + ".";
			int o = NangLo.bang(NangLo.bacTinh(p)).o();
			if (ds.size() >= o) return "Bậc lò này có " + o + " ô Nếp. Bỏ một Nếp trước đã.";
			ds.add(l);
		}
		HoSo.ghiChu(p, "maiam.nep", String.join(",", ds.stream().map(x -> x.ma).toList()));
		return null;
	}

	/** Mọi điều kiện trừ chuyện đang ở nhà mình, vì Phòng Ngủ vẫn giữ máu ở đó. */
	private static boolean dung(ServerPlayer p, Loai l) {
		if (!CongTac.bat("maiam") || !CongTac.bat("maiam.nep") || SoNha.so.ngung || HoiAm.giay(p) <= 0) return false;
		int viTri = daChon(p).indexOf(l);
		return viTri >= 0 && viTri < NangLo.bang(NangLo.bacTinh(p)).o() && coPhong(p, l) && !DungMay.itQuai(p) && !DungMay.canQuai(p);
	}

	private static boolean oNhaMinh(ServerPlayer p) {
		SoNha.Lo minh = SoNha.loCua(p.getUUID());
		return minh != null && HoiAm.trongNha.apply(p) == minh;
	}

	/** 0 khi không hiệu lực: cửa duy nhất của mọi hiệu ứng. */
	static double suc(ServerPlayer p, Loai l) {
		return dung(p, l) && !oNhaMinh(p) ? NangLo.bang(NangLo.bacTinh(p)).suc() : 0;
	}

	static boolean coHieuLuc(ServerPlayer p) {
		for (Loai l : Loai.values()) if (suc(p, l) > 0) return true;
		return false;
	}

	static void moiGiay(ServerPlayer p) {
		int mau = CongTac.bat("maiam.nep") && dung(p, Loai.NGU) ? NangLo.bang(NangLo.bacTinh(p)).mau() : 0;
		if (mau <= 0) {
			go(p);
			return;
		}
		AttributeInstance a = p.getAttribute(Attributes.MAX_ABSORPTION);
		if (a == null) return;
		AttributeModifier cu = a.getModifier(MA_HAP_THU);
		if (cu == null || cu.amount() != mau) a.addOrUpdateTransientModifier(new AttributeModifier(MA_HAP_THU, mau, AttributeModifier.Operation.ADD_VALUE));
		if (HoiAm.yen(p) >= CauHinh.nguGiay && p.getAbsorptionAmount() < mau) p.setAbsorptionAmount(mau);
	}

	static void go(ServerPlayer p) {
		AttributeInstance a = p.getAttribute(Attributes.MAX_ABSORPTION);
		if (a != null && a.getModifier(MA_HAP_THU) != null) a.removeModifier(MA_HAP_THU);
	}

	/** Mixin gọi: trả số độ bền thật sự hao. Phải thoát sớm khi tắt. */
	public static int doBen(@Nullable ServerPlayer p, int hao) {
		if (p == null || hao <= 0 || !CongTac.bat("maiam") || !CongTac.bat("maiam.nep")) return hao;
		double s = suc(p, Loai.XUONG);
		if (s <= 0) return hao;
		// lợi của Xưởng luôn trả bằng Hơi Ấm, kể cả việc không tính là cày như xúc đất, bay, chém quái lồng
		HoiAm.cay(p);
		int ra = 0;
		for (int i = 0; i < hao; i++) if (p.getRandom().nextDouble() >= s) ra++;
		return ra;
	}
}
