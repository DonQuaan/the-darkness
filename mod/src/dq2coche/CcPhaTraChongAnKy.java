package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Pha trà chống Ấn Ký (CC-189): đòn của quái làm đầy ba vạch trên người; trà dược thảo làm một vạch đầy chậm trong trận sắp tới. */
public final class CcPhaTraChongAnKy implements CoChe {
	static final String[] TEN = {"Chảy máu", "Buốt", "Choáng"};
	private static final List<String> LA = List.of("beetroot", "carrot", "potato");
	private static final String[] TEN_LA = {"củ dền", "cà rốt", "khoai tây"}, MAU = {"red", "aqua", "yellow"};
	private static final Set<String> QUAI_BUOT = Set.of("stray", "drowned", "guardian", "elder_guardian", "polar_bear");
	/** Đòn này làm đầy vạch nào: quái nước, quái tuyết hay vùng băng là Buốt; đòn mất từ 5 máu là Choáng; còn lại Chảy máu. */
	static int loai(String quai, boolean lanh, double st) { return lanh || QUAI_BUOT.contains(quai) ? 1 : st >= 5 ? 2 : 0; }

	static double nap(double st) { return Math.min(34, 8 + 4 * Math.max(0, st)); }
	/** Vạch còn lại sau dt tick không trúng đòn: giữ 6 giây rồi tụt 5 mỗi giây. */
	static double con(double v, int dt) { return Math.max(0, v - Math.max(0, dt - 120) / 20.0 * 5); }
	/** Hệ số nạp khi đang uống đúng trà: còn một nửa, giống lai càng kháng càng ít, thấp nhất một phần mười. */
	static double heTra(long khang) { return Math.max(0.1, 0.5 - Math.max(0, khang) / 100.0); }
	private static long khang(ServerPlayer p, int i) {
		return Bat.co("cc.vuon_duoc_lai_giong") ? HoSo.docSo(p, "cc.vuon_duoc_lai_giong.kh" + i) : 0;
	}
	@Override
	public void mo(KhungCoChe k) {
		int can = k.nguyen("can", 4), don = k.nguyen("don_che", 25), tran = k.nguyen("tran_gio", 6);
		k.biDanh((p, e, s, st) -> {
			if (st <= 0 || Guc.dangGuc(p)) return;
			double[] v = k.nho(p, "vach", () -> new double[4]); // ba vạch và tick trúng đòn gần nhất
			boolean lanh = Vung.cua(p.level(), p.blockPosition()).equals("nui_bang");
			int i = loai(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(), lanh, st), nay = Nhip2.tick();
			for (int j = 0; j < 3; j++) v[j] = con(v[j], nay - (int) v[3]);
			v[3] = nay;
			long conTra = HoSo.docSo(p, k.khoa("con"));
			boolean che = conTra > 0 && HoSo.docSo(p, k.khoa("loai")) == i + 1;
			if (conTra > 0) HoSo.ghiSo(p, k.khoa("con"), conTra - 1);
			v[i] += nap(st) * (che ? heTra(khang(p, i)) : 1);
			if (v[i] >= 100) {
				v[i] = 0;
				p.addEffect(new MobEffectInstance(i == 0 ? MobEffects.HUNGER : MobEffects.SLOWNESS, i == 2 ? 30 : 100, i == 2 ? 3 : 1));
				if (i != 1) p.addEffect(new MobEffectInstance(i == 0 ? MobEffects.WEAKNESS : MobEffects.MINING_FATIGUE, 80, 0));
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.7f, 0.7f);
				if (k.hoi(p, "day", 100)) Chu.nhanh(p, "Vạch " + TEN[i] + " đã đầy. Lùi lại, hoặc pha trà " + TEN_LA[i] + " cho lần sau.", ChatFormatting.RED);
			} else if (v[i] >= 50) k.nhanh(p, TEN[i] + " " + (int) v[i] + "/100" + (che ? ", trà đang đỡ" : ""), ChatFormatting.GRAY);
		});
		k.chet(p -> k.quen(p, "vach"));
		k.dungKhoi((p, tay, hit) -> {
			if (tay != InteractionHand.MAIN_HAND || Guc.dangGuc(p)) return InteractionResult.PASS;
			ItemStack la = p.getMainHandItem();
			int i = LA.indexOf(BuiltInRegistries.ITEM.getKey(la.getItem()).getPath());
			BlockPos am = hit.getBlockPos();
			if (i < 0 || !p.level().getBlockState(am).is(Blocks.WATER_CAULDRON)) return InteractionResult.PASS;
			BlockState lua = p.level().getBlockState(am.below()); // ấm là vạc nước đặt trên lửa trại đang cháy
			if (!(lua.getBlock() instanceof CampfireBlock) || !lua.getValue(CampfireBlock.LIT)) k.nhanh(p, "Ấm chưa nóng: kê vạc nước lên trên lửa trại đang cháy.", ChatFormatting.YELLOW);
			else if (la.getCount() < can) k.nhanh(p, "Cần cầm đủ " + can + " " + TEN_LA[i] + " mới pha được một ấm.", ChatFormatting.YELLOW);
			else if (HoSo.docSo(p, k.khoa("con")) > 0 && HoSo.docSo(p, k.khoa("loai")) == i + 1) k.nhanh(p, "Trà này còn tác dụng, khỏi pha thêm.", ChatFormatting.GRAY);
			else if (k.tranGio(p, "pha", 1, tran) == 0) k.nhanh(p, "Giờ chơi này bạn đã uống đủ trà.", ChatFormatting.GRAY);
			else {
				la.shrink(can);
				HoSo.ghiSo(p, k.khoa("loai"), i + 1); HoSo.ghiSo(p, k.khoa("con"), don);
				p.level().playSound(null, am.getX(), am.getY(), am.getZ(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1f, 1f);
				Chu.chat(p, "Đã uống trà " + TEN_LA[i] + ": vạch " + TEN[i] + " đầy chậm trong " + don + " đòn trúng người sắp tới.", ChatFormatting.GREEN);
			}
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:cauldron", (p, man) -> {
			man.them(Khoi.dong("Đòn quái làm đầy vạch trên người bạn; đầy thì bị khổ vài giây. Ngừng trúng đòn 6 giây thì vạch tụt dần."));
			double[] v = k.nho(p, "vach", () -> new double[4]);
			for (int i = 0; i < 3; i++) man.them(Khoi.thanh(TEN[i], con(v[i], Nhip2.tick() - (int) v[3]) / 100).mau(MAU[i]));
			long conTra = HoSo.docSo(p, k.khoa("con")), loai = HoSo.docSo(p, k.khoa("loai"));
			if (conTra > 0 && loai >= 1 && loai <= 3) man.them(Khoi.the("Đang có trà chống " + TEN[(int) loai - 1] + ", còn " + conTra + " đòn.").mon("minecraft:honey_bottle"));
			for (int i = 0; i < 3; i++) man.them(Khoi.muc(TEN[i] + ": cầm " + can + " " + TEN_LA[i] + ", bấm chuột phải vào vạc nước đặt trên lửa trại").mon("minecraft:" + LA.get(i)));
		}, (p, nut) -> {});
	}
}
