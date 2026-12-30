package dq2coche;

import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/** Ba loài chỉ tìm người săn đúng giờ: bình minh, giữa đêm, đêm trăng lưỡi liềm. Mỗi người mỗi đợt một con, ngoài trời, chỗ không đèn đuốc. */
public final class CcQuaiTheoGioVaTrang implements CoChe {
	private record Loai(String ten, String luc, EntityType<? extends Mob> than, String bieuTuong, String nl, String meo) {}
	private static final String[] TRANG = {"trăng tròn", "trăng vừa xế", "bán nguyệt cuối", "lưỡi liềm cuối", "không trăng", "lưỡi liềm đầu", "bán nguyệt đầu", "trăng gần tròn"};
	private final UUID suat = UUID.randomUUID();

	@Override
	public void mo(KhungCoChe k) {
		Loai[] loai = {new Loai("Xác Sương Sớm", "lúc bình minh", EntityTypes.HUSK, "minecraft:sand", "tro_canh", "Trúng đòn là bạn đói cồn cào, chém rồi lùi."),
			new Loai("Cung Thủ Canh Ba", "lúc giữa đêm", EntityTypes.STRAY, "minecraft:bow", "dong_an", "Tên của nó làm chậm chân, núp sau gốc cây rồi áp sát."),
			new Loai("Phù Thuỷ Lưỡi Liềm", "đêm trăng lưỡi liềm", EntityTypes.WITCH, "minecraft:glass_bottle", "dong_an", "Nó ném thuốc từ xa, lao vào đánh dồn.")};
		int[] thuong = {k.nguyen("tro_binh_minh", 4), k.nguyen("an_nua_dem", 1), k.nguyen("an_trang_khuyet", 2)};
		int tran = k.nguyen("tran", 6);
		double mau = k.so("mau", 36);
		k.moiNguoi(100, p -> goi(k, p, loai, mau));
		k.haQuai((p, e, nguon) -> {
			for (int g = 0; g < loai.length; g++) {
				if (!e.entityTags().contains("dq2.lich." + g)) continue;
				HoSo.congSo(p, k.khoa("ha" + g), 1);
				if (k.tranGio(p, "thuong", 1, tran) > 0) Chu.chat(p, "Săn đúng giờ: +" + NguyenLieu.roi(p, loai[g].nl, thuong[g]) + " " + NguyenLieu.ten(loai[g].nl), ChatFormatting.AQUA);
				else k.nhanh(p, "Giờ chơi này bạn đã nhận đủ " + tran + " lần thưởng săn đúng giờ.", ChatFormatting.GRAY);
			}
		});
		k.trang("minecraft:clock", (p, man) -> {
			long d = p.level().getOverworldClockTime();
			man.them(Khoi.dong("Trăng của đêm nay: " + TRANG[LichSan.pha(d)] + ". Muốn gặp chúng thì đứng ngoài trời, tránh xa đuốc. Thưởng tối đa " + tran + " lần mỗi giờ chơi."));
			for (int g = 0; g < loai.length; g++) {
				long con = LichSan.conLai(d, g);
				String bao = con == 0 ? "đang trong giờ" : "còn khoảng " + (con + 1199) / 1200 + " phút";
				man.them(Khoi.muc(loai[g].ten + " ra " + loai[g].luc + ", " + bao + ". Bạn đã hạ " + HoSo.docSo(p, k.khoa("ha" + g)) + ".").mon(loai[g].bieuTuong));
			}
		}, (p, nut) -> {});
	}

	private void goi(KhungCoChe k, ServerPlayer p, Loai[] loai, double mau) {
		ServerLevel w = p.level();
		long d = w.getOverworldClockTime();
		int g = LichSan.gio(d);
		if (g < 0 || Guc.dangGuc(p) || w.dimension() != Level.OVERWORLD || w.getDifficulty() == Difficulty.PEACEFUL || !w.getGameRules().get(GameRules.SPAWN_MOBS)) return;
		if (CcKheNutBongToi.coTran.test(w, p.blockPosition())) return; // đang đánh boss hay raid thì không thả thêm
		if (HoSo.docSo(p, k.khoa("dot")) == LichSan.dot(d) + 1 || !w.canSeeSky(p.blockPosition()) || SuatQuai.con(suat) <= 0) return;
		double huong = p.getRandom().nextDouble() * Math.PI * 2, xa = 10 + p.getRandom().nextDouble() * 5;
		Mob m = tha(w, loai[g].than, p.getX() + Math.cos(huong) * xa, p.getZ() + Math.sin(huong) * xa, p.getBlockY(), 8, true);
		if (m == null) return; // chưa có chỗ đứng, lượt sau thử lại
		m.setCustomName(Component.literal(loai[g].ten));
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau);
		m.setHealth((float) mau);
		if (g == 1) m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		if (g == 1) m.setDropChance(EquipmentSlot.MAINHAND, 0);
		m.addTag("dq2.lich." + g);
		SuatQuai.nhan(suat, m);
		HoSo.ghiSo(p, k.khoa("dot"), LichSan.dot(d) + 1);
		Chu.chat(p, loai[g].ten + " vừa mò tới gần bạn. " + loai[g].meo, ChatFormatting.GOLD);
	}

	/** Thả một con đứng trên mặt đất tại (x, z); toi: chỉ nhận chỗ không có đèn đuốc. null khi chỗ ấy không đứng được. */
	static @Nullable Mob tha(ServerLevel w, EntityType<? extends Mob> than, double x, double z, int quanhY, int lechY, boolean toi) {
		BlockPos cot = BlockPos.containing(x, quanhY, z);
		if (!w.isLoaded(cot)) return null;
		BlockPos o = w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cot);
		if (Math.abs(o.getY() - quanhY) > lechY || !w.getFluidState(o.below()).isEmpty() || toi && w.getBrightness(LightLayer.BLOCK, o) > 0) return null;
		Mob m = than.create(w, EntitySpawnReason.EVENT);
		if (m == null) return null;
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		return w.noCollision(m) && w.addFreshEntity(m) ? m : null;
	}
}

/** Phần tính giờ săn; d là đồng hồ thế giới (0 là lúc mặt trời mọc). */
final class LichSan {
	/** 0 bình minh, 1 giữa đêm, 2 đêm trăng lưỡi liềm, -1 ngoài giờ. */
	public static int gio(long d) {
		long t = Math.floorMod(d, 24000L);
		return t >= 23000 || t < 1000 ? 0 : t >= 17000 && t < 19000 ? 1 : t >= 13000 && khuyet(pha(d)) ? 2 : -1;
	}

	/** Pha trăng theo timeline của game: 0 trăng tròn, 4 không trăng, 3 và 5 là lưỡi liềm. */
	public static int pha(long d) { return (int) (Math.floorMod(d, 192000L) / 24000); }
	public static boolean khuyet(int pha) { return pha == 3 || pha == 5; }
	/** Mã đợt săn: bình minh vắt qua hai ngày vẫn là một đợt. */
	public static long dot(long d) { return Math.floorDiv(d + 1000, 24000L) * 3 + gio(d); }

	/** Số tick tới lần mở kế của giờ săn g; 0 khi đang trong giờ. */
	public static long conLai(long d, int g) {
		if (gio(d) == g) return 0;
		if (g < 2) return Math.floorMod((g == 0 ? 23000 : 17000) - d, 24000L);
		for (long ngay = Math.floorDiv(d, 24000L); ; ngay++) for (long t : new long[] {13000, 19000}) {
			long moc = ngay * 24000 + t;
			if (moc > d && khuyet(pha(moc))) return moc - d;
		}
	}
}
