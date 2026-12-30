package dq2coche;

import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Suối nước dưỡng thương: bể 3x3 có thành và nguồn nhiệt dưới đáy; ngâm để liền vết thương sâu và gỡ lời nguyền nhẹ. */
public final class CcSuoiNuocDuongThuong implements CoChe {
	static final int KHAC = 0, NUOC = 1, DAC = 2, NHIET = 3;
	private static final Set<String> NHE = Set.of("weakness", "slowness", "mining_fatigue", "nausea", "hunger", "unluck", "blindness", "darkness", "poison");

	/** Loại khối tại độ lệch so với ô nước giữa bể. */
	interface MauBe { int loai(int dx, int dy, int dz); }
	/** 9 ô nước nguồn trên đáy đặc, 12 khối thành bốn phía (góc tuỳ ý), nguồn nhiệt cách đáy giữa bể ngay phía dưới. */
	static boolean duMau(MauBe m) {
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (m.loai(x, 0, z) != NUOC || m.loai(x, -1, z) != DAC) return false;
		for (int i = -1; i <= 1; i++) if (m.loai(i, 0, -2) < DAC || m.loai(i, 0, 2) < DAC || m.loai(-2, 0, i) < DAC || m.loai(2, 0, i) < DAC) return false; // thành bằng magma vẫn là thành
		return m.loai(0, -2, 0) == NHIET;
	}

	/** Vết thương còn lại; dưới nửa điểm máu thì coi như lành. */
	static double con(double vet, double luong) { return vet - luong < 0.5 ? 0 : vet - luong; }
	/** Chỉ hiệu ứng xấu cấp I, II trong danh sách mới là lời nguyền nhẹ. */
	static boolean goDuoc(String hieuUng, int cap) { return cap <= 1 && NHE.contains(hieuUng); }
	@Override
	public void mo(KhungCoChe k) {
		int cho = Math.max(1, k.nguyen("ngam_giay", 8)), moiGiay = k.nguyen("mau_moi_giay", 2), yen = k.nguyen("yen", 100);
		int tranMau = k.nguyen("tran_mau", 40), tranGo = k.nguyen("tran_go", 4);
		k.moiNguoi(20, p -> {
			int[] dem = k.nho(p, "ngam", () -> new int[1]);
			dem[0] = Nhip2.tuGiaoChien(p) >= yen && !Guc.dangGuc(p) && trongBe(p) ? dem[0] + 1 : 0;
			if (dem[0] == 0) return;
			p.level().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1.1, p.getZ(), 2, 0.9, 0.1, 0.9, 0.01);
			if (dem[0] == 1) k.nhanh(p, "Nước ấm ngấm vào người. Ngâm yên một lát.", ChatFormatting.AQUA);
			double vet = Bat.co("cc.vet_thuong_sau") ? HoSo.docThuc(p, "cc.vet_thuong_sau.sau") : 0; // khoá hồ sơ của Vết thương sâu; đang tắt thì không đụng
			int duoc = vet > 0 ? k.tranGio(p, "mau", moiGiay, tranMau) : 0;
			if (duoc > 0) lanh(k, p, con(vet, duoc));
			if (dem[0] % cho != 0) return;
			List<MobEffectInstance> xau = p.getActiveEffects().stream()
				.filter(h -> goDuoc(h.getEffect().unwrapKey().map(x -> x.identifier().getPath()).orElse(""), h.getAmplifier())).toList();
			boolean go = !xau.isEmpty() && k.tranGio(p, "go", 1, tranGo) > 0;
			if (go) { for (MobEffectInstance h : xau) p.removeEffect(h.getEffect()); Chu.chat(p, "Nước ấm đã rửa trôi lời nguyền nhẹ trên người bạn.", ChatFormatting.GREEN); }
			if (vet > 0 && duoc == 0 || !go && !xau.isEmpty()) k.nhanh(p, "Giờ này suối đã chữa đủ, chơi thêm một lát rồi quay lại.", ChatFormatting.YELLOW);
		});
		k.trang("minecraft:water_bucket", (p, man) -> {
			man.them(trongBe(p) ? Khoi.dong("Bạn đang ngâm trong một bể đúng mẫu.").mau("green") : Khoi.dong("Chưa thấy bể đúng mẫu quanh chỗ bạn đứng.").mau("gray"));
			man.them(Khoi.dong("Mặt bể: 9 ô nước nguồn xếp vuông 3x3, sâu một khối, bốn phía có thành (mỗi phía 3 khối, góc để gì cũng được)."));
			man.them(Khoi.dong("Đáy: một lớp khối đặc. Ngay dưới ô đáy chính giữa đặt lửa trại đang cháy, khối dung nham (magma) hoặc nguồn dung nham."));
			man.them(Khoi.dong("Vào bể, đừng đánh nhau: vết thương sâu liền dần, cứ " + cho + " giây gỡ yếu ớt, chậm chạp, độc, mù và các lời nguyền nhẹ khác cấp I, II."));
			man.them(Khoi.dong("Mỗi giờ chơi liền tối đa " + tranMau + " máu vết thương và gỡ lời nguyền " + tranGo + " lần.").mau("gray"));
		}, (p, nut) -> {});
	}

	private static void lanh(KhungCoChe k, ServerPlayer p, double moi) {
		HoSo.ghiThuc(p, "cc.vet_thuong_sau.sau", moi);
		var a = p.getAttribute(Attributes.MAX_HEALTH); // còn vết thì Vết thương sâu tự chỉnh, hết hẳn thì phải gỡ ở đây
		if (moi == 0 && a != null) a.removeModifier(Identifier.fromNamespaceAndPath("the-darkness", "vet_thuong_sau"));
		if (moi > 0) k.nhanh(p, "Vết thương đang liền trong nước ấm.", ChatFormatting.GREEN);
		else Chu.chat(p, "Vết thương đã liền hẳn.", ChatFormatting.GREEN); // một lần mỗi vết, không bị dòng trước che mất
	}

	private static boolean trongBe(ServerPlayer p) {
		if (!p.isInWater()) return false;
		ServerLevel w = p.level();
		for (BlockPos giua : BlockPos.betweenClosed(p.blockPosition().offset(-1, 0, -1), p.blockPosition().offset(1, 0, 1)))
			if (duMau((dx, dy, dz) -> loai(w, giua.offset(dx, dy, dz)))) return true;
		return false;
	}

	private static int loai(ServerLevel w, BlockPos o) {
		BlockState s = w.getBlockState(o);
		if (s.is(Blocks.WATER)) return s.getFluidState().isSource() ? NUOC : KHAC;
		if (s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.LAVA) || s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) return NHIET;
		return s.getCollisionShape(w, o).isEmpty() ? KHAC : DAC;
	}
}
