package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;

/** Ngủ ngon theo giường (CC-187): phòng quanh giường càng đủ đồ thì ngủ dậy được thêm máu tối đa trong một ngày chơi. */
public final class CcNguNgonTheoGiuong implements CoChe {
	static final List<String> DO = List.of("Đèn đủ sáng chỗ giường", "Cửa ra vào", "Thảm trải sàn", "Chậu hoa", "Tủ đồ (rương hoặc thùng)", "Kệ sách");
	private static final Identifier MA = Identifier.fromNamespaceAndPath("the-darkness", "ngu_ngon");
	private static final int MAI = 1 << 6;
	private record Giac(BlockPos giuong, long ngay) {} // chỗ giường và ngày game lúc nằm xuống: dậy sang ngày mới là ngủ trọn đêm

	/** Vị trí trong DO của một khối (theo mã khối), -1 khi khối không tính. Đèn đo bằng ánh sáng nên không nằm ở đây. */
	static int loaiDo(String khoi) {
		if (khoi.endsWith("_door") || khoi.endsWith("_carpet")) return khoi.endsWith("_door") ? 1 : 2;
		if (khoi.startsWith("potted_")) return 3;
		if (khoi.endsWith("chest") || khoi.equals("barrel") || khoi.endsWith("shulker_box")) return 4;
		return khoi.endsWith("bookshelf") || khoi.equals("lectern") ? 5 : -1;
	}
	/** Bậc phòng: không mái thì 0; cứ moiBac món trong mặt nạ là thêm một bậc. */
	static int bac(boolean mai, int mon, int moiBac, int toiDa) {
		return mai ? Math.max(0, Math.min(toiDa, Integer.bitCount(mon) / Math.max(1, moiBac))) : 0;
	}

	@Override
	public void mo(KhungCoChe k) {
		int moiBac = k.nguyen("do_moi_bac", 2), toiDa = k.nguyen("bac_toi_da", 3), mau = k.nguyen("mau_moi_bac", 2);
		int lau = k.nguyen("lau_tick", 24000), tran = k.nguyen("tran_gio", 2), r = Math.clamp(k.nguyen("ban_kinh", 3), 1, 4);
		k.moiNguoi(10, p -> {
			Giac[] ngu = k.nho(p, "ngu", () -> new Giac[1]);
			long nay = Ngay.homNay(p.level().getServer());
			if (p.isSleeping()) {
				if (ngu[0] == null) ngu[0] = p.getSleepingPos().map(o -> new Giac(o, nay)).orElse(null);
				return;
			}
			Giac g = ngu[0];
			ngu[0] = null;
			if (g != null && nay > g.ngay) {
				ServerLevel w = p.level(); BlockPos giuong = g.giuong;
				boolean mai = w.getHeight(Heightmap.Types.MOTION_BLOCKING, giuong.getX(), giuong.getZ()) > giuong.getY() + 1;
				int mon = quet(w, giuong, r), b = bac(mai, mon, moiBac, toiDa);
				HoSo.ghiSo(p, k.khoa("do"), mon | (mai ? MAI : 0));
				if (b == 0) Chu.chat(p, "Giấc ngủ chưa ngon: phòng cần mái che và thêm đồ. Xem trang Ngủ ngon theo giường.", ChatFormatting.GRAY);
				else if (k.tranGio(p, "giac", 1, tran) == 0) k.nhanh(p, "Giờ chơi này bạn đã ngủ bù đủ rồi.", ChatFormatting.GRAY);
				else {
					HoSo.ghiSo(p, k.khoa("bac"), b); HoSo.ghiSo(p, k.khoa("het"), daChoi(p) + lau);
					Chu.chat(p, "Ngủ ngon: thêm " + b * mau / 2 + " tim tối đa trong " + lau / 1200 + " phút chơi.", ChatFormatting.GREEN);
				}
			}
			dat(p, daChoi(p) < HoSo.docSo(p, k.khoa("het")) ? HoSo.docSo(p, k.khoa("bac")) * mau : 0);
		});
		k.chet(p -> k.quen(p, "ngu")); Nhip2.moiNguoi(100, p -> { if (!k.bat()) { dat(p, 0); k.quen(p, "ngu"); } }); // tắt giữa chừng thì gỡ tim và quên giấc dở
		k.trang("minecraft:red_bed", (p, man) -> {
			man.them(Khoi.dong("Ngủ trọn đêm trong phòng có mái: cứ " + moiBac + " món bên dưới là thêm một bậc, nhiều nhất " + toiDa + " bậc, mỗi bậc " + mau / 2 + " tim tối đa."));
			long con = HoSo.docSo(p, k.khoa("het")) - daChoi(p), mon = HoSo.docSo(p, k.khoa("do"));
			if (con > 0) man.them(Khoi.thanh("Tim thưởng còn khoảng " + Math.ceilDiv(con, 1200) + " phút chơi", con / (double) lau));
			man.them(Khoi.muc("Mái che trên giường").mau((mon & MAI) != 0 ? "green" : "gray"));
			for (int i = 0; i < DO.size(); i++) man.them(Khoi.muc(DO.get(i)).mau((mon >> i & 1) != 0 ? "green" : "gray"));
			man.them(Khoi.dong("Màu xanh là món có trong lần ngủ gần nhất, tính trong " + r + " khối quanh giường.").mau("gray"));
		}, (p, nut) -> {});
	}

	private static int quet(ServerLevel w, BlockPos g, int r) {
		int co = w.getBrightness(LightLayer.BLOCK, g) >= 8 ? 1 : 0;
		for (BlockPos o : BlockPos.betweenClosed(g.offset(-r, -1, -r), g.offset(r, 3, r))) {
			int i = w.isLoaded(o) ? loaiDo(BuiltInRegistries.BLOCK.getKey(w.getBlockState(o).getBlock()).getPath()) : -1;
			if (i > 0) co |= 1 << i;
		}
		return co;
	}
	private static long daChoi(ServerPlayer p) { return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)); }

	private static void dat(ServerPlayer p, long them) {
		var a = p.getAttribute(Attributes.MAX_HEALTH);
		var cu = a == null ? null : a.getModifier(MA);
		if (a == null || (cu == null ? 0 : cu.amount()) == them) return;
		if (them > 0) a.addOrUpdateTransientModifier(new AttributeModifier(MA, them, AttributeModifier.Operation.ADD_VALUE));
		else a.removeModifier(MA);
	}
}
