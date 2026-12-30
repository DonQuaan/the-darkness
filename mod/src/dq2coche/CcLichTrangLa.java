package dq2coche;

import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.lang.reflect.Field;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Lịch trăng lạ: ngoài trăng máu còn đêm trăng bạc và trăng xanh, mỗi đêm đổi quái, câu cá và việc ở đe theo một kiểu. */
public final class CcLichTrangLa implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int chuKy = Math.max(2, k.nguyen("chu_ky", 8)), bac = k.nguyen("ngay_bac", 3), xanh = k.nguyen("ngay_xanh", 7);
		int chac = k.nguyen("chac_oc", 8), tranCa = k.nguyen("tran_ca", 16), xp = k.nguyen("xp", 4), tranXp = k.nguyen("tran_xp", 120);
		int tranRen = k.nguyen("tran_ren", 3), tranLuyen = k.nguyen("tran_luyen", 16);
		double gay = k.so("gay_xac_song", 1.2), sua = k.so("sua", 0.25), tiLe = k.so("ti_le_oc", 0.12);
		Function<ServerPlayer, String> nay = p -> {
			long gio = p.level().getServer().overworld().getOverworldClockTime();
			return p.level().dimension() == Level.OVERWORLD && dem(gio) && !trangMau() ? loai(Math.floorDiv(gio, 24000L), chuKy, bac, xanh) : "";
		};
		k.lopDon(d -> d.nguoiDanh() && d.doi().is(EntityTypeTags.UNDEAD) && nay.apply(d.nguoi()).equals("bac") ? gay : 1);
		k.moiNguoi(20, p -> {
			int ca = p.getStats().getValue(Stats.CUSTOM.get(Stats.FISH_CAUGHT));
			int[] cu = k.nho(p, "ca", () -> new int[] {ca, Nhip2.tick()});
			int moi = Nhip2.tick() - cu[1] <= 40 ? ca - cu[0] : 0; // công tắc vừa bật lại thì không tính cá đã câu lúc tắt
			cu[0] = ca;
			cu[1] = Nhip2.tick();
			String t = nay.apply(p);
			if (t.isEmpty()) return;
			if (k.hoi(p, "bao", 12000)) k.nhanh(p, t.equals("bac") ? "Đêm trăng bạc: xác sống yếu thế, câu thêm cá, ngồi bấm đe để hàn đồ mẻ." : "Đêm trăng xanh: quái chạy nhanh, câu có vỏ ốc, ngồi bấm đe để luyện quặng thô.", ChatFormatting.AQUA);
			var hieuUng = t.equals("bac") ? MobEffects.GLOWING : MobEffects.SPEED;
			for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), x -> x instanceof Enemy && x.isAlive() && x.getMaxHealth() <= 100 && CcDenLinhKhoiPhuc.thuong(x.entityTags()))) m.addEffect(new MobEffectInstance(hieuUng, 60, 0));
			if (moi <= 0) return;
			int duoc = k.tranGio(p, "ca", moi, tranCa);
			if (duoc <= 0) return;
			if (t.equals("bac")) {
				k.qua(p, "minecraft:cod", duoc);
				return;
			}
			p.giveExperiencePoints(duoc * xp);
			String kh = Mon2.khoa(k.khoa("truot"));
			long truot = HoSo.docSo(p, kh);
			boolean trung = Mon2.trung(p.getRandom().nextDouble(), tiLe, truot, chac);
			HoSo.ghiSo(p, kh, trung ? 0 : truot + 1);
			if (trung) k.qua(p, "minecraft:nautilus_shell", 1);
		});
		k.haQuai((p, e, s) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e) || Guc.dangGuc(p) || !nay.apply(p).equals("xanh")) return;
			int duoc = k.tranGio(p, "xp", xp, tranXp);
			if (duoc > 0) p.giveExperiencePoints(duoc);
		});
		k.dungKhoi((p, tay, o) -> {
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.level().getBlockState(o.getBlockPos()).is(BlockTags.ANVIL) || Guc.dangGuc(p)) return InteractionResult.PASS;
			String t = nay.apply(p);
			ItemStack s = p.getItemInHand(tay);
			String thoi = !s.getComponentsPatch().isEmpty() ? null : s.is(Items.RAW_IRON) ? "minecraft:iron_ingot" : s.is(Items.RAW_GOLD) ? "minecraft:gold_ingot" : s.is(Items.RAW_COPPER) ? "minecraft:copper_ingot" : null;
			boolean han = t.equals("bac") && s.isDamaged();
			if (!han && !(t.equals("xanh") && thoi != null)) return InteractionResult.PASS;
			int n = han ? k.tranGio(p, "ren", 1, tranRen) : k.tranGio(p, "luyen", Math.min(8, s.getCount()), tranLuyen);
			if (n == 0) {
				k.nhanh(p, "Đe đã hết lượt trong giờ chơi này, chơi thêm một lúc rồi quay lại.", ChatFormatting.GRAY);
				return InteractionResult.SUCCESS;
			}
			if (han) s.setDamageValue(suaXong(s.getDamageValue(), s.getMaxDamage(), sua));
			else {
				s.shrink(n);
				k.qua(p, thoi, n * 2);
			}
			p.level().playSound(null, o.getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.5f);
			k.nhanh(p, han ? "Đe trăng bạc hàn lại một phần độ bền." : "Đe trăng xanh luyện " + n + " quặng thô thành " + n * 2 + " thỏi.", ChatFormatting.AQUA);
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:clock", (p, man) -> {
			long ngay = ngayToi(p.level().getServer().overworld().getOverworldClockTime());
			man.them(Khoi.the("Trăng bạc " + bao(conLai(ngay, chuKy, bac))).mon("minecraft:iron_ingot"))
				.them(Khoi.dong("Xác sống chịu đòn nặng hơn, quái quanh bạn lộ bóng. Mỗi con cá câu được kèm thêm một con cá tuyết. Ngồi xuống bấm đe khi cầm đồ mẻ để hàn lại một phần."))
				.them(Khoi.the("Trăng xanh " + bao(conLai(ngay, chuKy, xanh))).mon("minecraft:lapis_lazuli"))
				.them(Khoi.dong("Quái chạy nhanh hơn, hạ được thì thêm kinh nghiệm. Câu cá có thêm kinh nghiệm, đôi khi lên vỏ ốc anh vũ. Ngồi xuống bấm đe khi cầm quặng thô để được gấp đôi thỏi."))
				.them(Khoi.dong("Chỉ tính ở thế giới thường vào ban đêm. Gặp đêm trăng máu thì trăng máu lấn át.").mau("gray"));
		}, (p, nut) -> {});
	}

	/** Cờ trăng máu của mod ssbm, tìm một lần; null khi server không có mod ấy. */
	private static final Field MAU = timMau();

	private static Field timMau() {
		try {
			return Class.forName("anchikai.ssbm.ServerSideBloodMoon").getField("bloodMoonActive");
		} catch (ReflectiveOperationException e) {
			return null;
		}
	}

	private static boolean trangMau() {
		try {
			return MAU != null && MAU.getBoolean(null);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException("không đọc được cờ trăng máu", e);
		}
	}

	static boolean dem(long gio) {
		long t = Math.floorMod(gio, 24000L);
		return t >= 13000 && t < 23000;
	}

	/** Ngày của đêm sắp tới hoặc đang diễn ra: hết đêm (từ 23000) là tính sang ngày sau. */
	static long ngayToi(long gio) {
		return Math.floorDiv(gio + 1000, 24000L);
	}

	/** Trăng của ngày này: "bac", "xanh" hoặc rỗng. */
	static String loai(long ngay, int chuKy, int bac, int xanh) {
		return conLai(ngay, chuKy, bac) == 0 ? "bac" : conLai(ngay, chuKy, xanh) == 0 ? "xanh" : "";
	}

	/** Còn mấy ngày nữa tới ngày dich trong chu kỳ; 0 là đúng hôm nay. */
	static int conLai(long ngay, int chuKy, int dich) {
		return (int) Math.floorMod(dich - ngay, (long) chuKy);
	}

	static String bao(int con) {
		return con == 0 ? "lên đêm nay" : "còn " + con + " ngày nữa";
	}

	/** Độ mẻ sau khi hàn một phần tiLe độ bền tối đa. */
	static int suaXong(int me, int toiDa, double tiLe) {
		return Math.max(0, me - (int) Math.ceil(toiDa * tiLe));
	}
}
