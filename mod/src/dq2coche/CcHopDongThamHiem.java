package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;

/** Hợp đồng thám hiểm: bảng là bàn vẽ bản đồ ở căn cứ. Đơn chỉ tới một công trình chưa vào; vào được thì nhận tín vật, mang về bảng lấy thưởng theo độ xa. */
public final class CcHopDongThamHiem implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		k.dungKhoi((p, tay, o) -> {
			ItemStack cam = p.getMainHandItem();
			boolean tinVat = LuatHopDong.the(cam).contains("cc120");
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || Guc.dangGuc(p) || !tinVat && !cam.isEmpty() || !p.level().getBlockState(o.getBlockPos()).is(Blocks.CARTOGRAPHY_TABLE)) return InteractionResult.PASS;
			bang(k, p)[0] = GlobalPos.of(p.level().dimension(), o.getBlockPos().immutable());
			if (tinVat) nop(k, p, cam);
			else k.moTrang(p);
			return InteractionResult.SUCCESS;
		});
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.sau(1, () -> {
			if (p.isRemoved() || HoSo.docSo(p, k.khoa("dung")) == 0) return;
			HoSo.ghiSo(p, Mon2.khoa(k.khoa("vao." + ma)), 1);
			if (!ma.equals(HoSo.docChu(p, k.khoa("don"))) || p.getInventory().hasAnyMatching(s -> ma.equals(LuatHopDong.the(s).getStringOr("cc120", "")))) return;
			ItemStack vat = LuatHopDong.tinVat(ma, p, (int) xaToiBang(k, p, p.level().dimension().identifier().toString(), hop.getCenter()));
			Chu.chat(p, p.getInventory().add(vat) ? "Đã lấy được tín vật. Mang về bảng, cầm nó rồi cúi bấm vào bảng." : "Túi đầy nên chưa lấy được tín vật. Dọn một ô rồi ra vào lại.", ChatFormatting.GREEN);
		}));
		k.trang("minecraft:cartography_table", (p, man) -> {
			String don = HoSo.docChu(p, k.khoa("don"));
			man.them(Khoi.dong("Đã xong " + HoSo.docSo(p, k.khoa("xong")) + " đơn. Nơi càng xa bảng, thưởng càng nhiều."));
			if (don.isEmpty()) man.them(Khoi.dong("Chưa treo đơn nào. Ở căn cứ, cúi bấm tay không vào bàn vẽ bản đồ rồi nhận đơn.")).nut("nhan", "Nhận đơn mới");
			else man.them(Khoi.the("Tới " + LuatHopDong.tenCua(don) + ", " + HoSo.docChu(p, k.khoa("noi")))).them(Khoi.muc("Vào trong nơi ấy để lấy tín vật, mang về đúng bảng đã nhận đơn.")).nut("bo", "Bỏ đơn này");
		}, (p, nut) -> {
			if (nut.equals("nhan")) nhan(k, p);
			else if (nut.equals("bo")) HoSo.ghiChu(p, k.khoa("don"), "");
			k.moTrang(p);
		});
	}

	private static void nhan(KhungCoChe k, ServerPlayer p) {
		GlobalPos bang = bang(k, p)[0];
		boolean gan = bang != null && bang.dimension().equals(p.level().dimension()) && p.blockPosition().closerThan(bang.pos(), 8);
		List<String> con = new ArrayList<>();
		if (gan && !k.hoi(p, "nhan", 100)) {
			Chu.nhanh(p, "Bảng chưa chép xong đơn mới, đợi vài giây rồi bấm lại.", ChatFormatting.YELLOW);
			return;
		}
		if (gan && Bat.co("nd.congtrinh") && HoSo.docChu(p, k.khoa("don")).isEmpty()) Kho2.tatCa("congtrinh").forEach((ma, o) -> {
			if (!Json2.co(o, "nhap", false) && HoSo.docSo(p, Mon2.khoa("diachi." + ma)) == 0 && HoSo.docSo(p, Mon2.khoa(k.khoa("vao." + ma))) == 0) con.add(ma);
		});
		if (con.isEmpty()) {
			Chu.nhanh(p, gan ? "Chưa có công trình lạ nào để treo đơn." : "Cúi bấm vào bàn vẽ bản đồ ở căn cứ rồi mới nhận đơn.", ChatFormatting.YELLOW);
			return;
		}
		// công trình 2.0 chỉ có trong Miền Thắp Đêm; bảng ở ngoài miền thì đường đi tính từ tâm miền
		ServerLevel mien = p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse("thapdem:mien")));
		boolean trongMien = mien != null && bang.dimension().equals(mien.dimension());
		BlockPos goc = trongMien ? bang.pos() : BlockPos.ZERO;
		boolean[] doi = {false};
		doi[0] = chonNoi(k, p, con, mien, goc, 1, (q, chon, o) -> {
			treo(k, q, bang, chon, o == null ? null : "trong Miền Thắp Đêm, " + LuatHopDong.duong(o.getX() - goc.getX(), o.getZ() - goc.getZ()) + (trongMien ? " tính từ bảng" : " tính từ tâm miền"));
			if (doi[0]) Chu.chat(q, "Đơn đã treo: tới " + LuatHopDong.tenCua(chon) + ", " + HoSo.docChu(q, k.khoa("noi")) + ".", ChatFormatting.GREEN);
		});
		if (doi[0]) Chu.chat(p, "Bảng đang dò đường, vài giây nữa đơn mới treo lên.", ChatFormatting.GRAY);
	}

	private interface CoNoi {
		void xong(ServerPlayer p, String ma, BlockPos o);
	}

	/** Bốc tối đa ba nơi tới khi có nơi định được hướng; cả ba đều chưa thì lấy nơi cuối, o là null. Trả true khi còn phải đợi dò. */
	private static boolean chonNoi(KhungCoChe k, ServerPlayer p, List<String> con, ServerLevel mien, BlockPos goc, int lan, CoNoi khi) {
		String chon = con.get(p.getRandom().nextInt(con.size()));
		if (mien == null) {
			khi.xong(p, chon, null);
			return false;
		}
		boolean[] sau = {false};
		boolean doi = Noi.noi.hoi(p, mien, goc, chon, (q, o) -> {
			if (!k.bat() || !HoSo.docChu(q, k.khoa("don")).isEmpty()) return;
			if (o != null || lan >= 3) khi.xong(q, chon, o);
			else sau[0] = chonNoi(k, q, con, mien, goc, lan + 1, khi);
		});
		return doi || sau[0];
	}

	private static void treo(KhungCoChe k, ServerPlayer p, GlobalPos bang, String chon, String noi) {
		HoSo.ghiChu(p, k.khoa("don"), chon);
		HoSo.ghiChu(p, k.khoa("noi"), noi != null ? noi : "hay gặp ở vùng " + Vung.ten(Json2.chu(Kho2.mot("congtrinh", chon), "vung", "")) + " trong Miền Thắp Đêm");
		HoSo.ghiChu(p, k.khoa("chieu"), bang.dimension().identifier().toString());
		HoSo.ghiSo(p, k.khoa("x"), bang.pos().getX());
		HoSo.ghiSo(p, k.khoa("z"), bang.pos().getZ());
		HoSo.ghiSo(p, k.khoa("dung"), 1);
	}

	private static void nop(KhungCoChe k, ServerPlayer p, ItemStack vat) {
		CompoundTag c = LuatHopDong.the(vat);
		String chieu = p.level().dimension().identifier().toString();
		boolean dungDon = c.getStringOr("chu", "").equals(p.getUUID().toString()) && c.getStringOr("cc120", "").equals(HoSo.docChu(p, k.khoa("don")));
		boolean dungBang = chieu.equals(HoSo.docChu(p, k.khoa("chieu"))) && xaToiBang(k, p, chieu, bang(k, p)[0].pos()) <= 32;
		int thuong = LuatHopDong.thuong(c.getIntOr("xa", 0), k.nguyen("thuong_goc", 2), k.so("khoi_moi_nac", 300), k.nguyen("thuong_toi_da", 10));
		int duoc = dungDon && dungBang ? k.tranGio(p, "thuong", thuong, k.nguyen("tran_gio", 20)) : 0;
		if (duoc <= 0) {
			Chu.nhanh(p, !dungDon ? "Tín vật này không thuộc đơn bạn đang treo." : !dungBang ? "Tín vật phải nộp ở bảng đã nhận đơn." : "Bảng đã hết thưởng cho giờ chơi này. Giữ tín vật, chơi thêm rồi nộp.", ChatFormatting.YELLOW);
			return;
		}
		vat.shrink(1);
		HoSo.ghiChu(p, k.khoa("don"), "");
		HoSo.congSo(p, k.khoa("xong"), 1);
		k.qua(p, "nl:dong_an", duoc);
		if (duoc < thuong) Chu.chat(p, "Đơn này đáng " + thuong + " Đồng Ấn nhưng giờ chơi này bảng chỉ còn " + duoc + ".", ChatFormatting.GRAY);
	}

	private static double xaToiBang(KhungCoChe k, ServerPlayer p, String chieu, BlockPos o) {
		return LuatHopDong.doXa(HoSo.docChu(p, k.khoa("chieu")), HoSo.docSo(p, k.khoa("x")), HoSo.docSo(p, k.khoa("z")), chieu, o.getX(), o.getZ());
	}

	private static GlobalPos[] bang(KhungCoChe k, ServerPlayer p) { return k.nho(p, "bang", () -> new GlobalPos[1]); }
}

/** Phần tính và đồ đọc của hợp đồng thám hiểm. */
final class LuatHopDong {
	static int thuong(double xa, int goc, double moiNac, int toiDa) {
		return (int) Math.max(0, Math.min(toiDa, goc + Math.floor(Math.max(0, xa) / Math.max(1, moiNac))));
	}

	static String tenCua(String ma) {
		return Json2.chu(Kho2.tatCa("congtrinh").getOrDefault(ma, new JsonObject()), "ten", ma);
	}

	/** Tín vật của đơn: ghi loại công trình, người nhận đơn và độ xa lúc lấy. */
	static ItemStack tinVat(String ma, ServerPlayer p, int xa) {
		CompoundTag c = new CompoundTag();
		c.putString("cc120", ma);
		c.putString("chu", p.getUUID().toString());
		c.putInt("xa", xa);
		ItemStack vat = new ItemStack(Items.PAPER);
		vat.set(DataComponents.CUSTOM_DATA, CustomData.of(c));
		vat.set(DataComponents.CUSTOM_NAME, Chu.hien("Tín vật: " + tenCua(ma), ChatFormatting.GOLD));
		return vat;
	}

	static CompoundTag the(ItemStack s) {
		return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
	}

	/** Khoảng cách ngang từ bảng tới nơi đến; Nether tính gấp 8, sang chiều khác nữa thì tính từ tâm chiều ấy. */
	static double doXa(String chieuBang, double bx, double bz, String chieu, double x, double z) {
		boolean a = chieuBang.equals("minecraft:the_nether"), b = chieu.equals("minecraft:the_nether");
		if (!chieuBang.equals(chieu) && !(a && chieu.equals("minecraft:overworld")) && !(b && chieuBang.equals("minecraft:overworld"))) return Math.hypot(x, z);
		double sBang = a && !b ? 8 : 1, sDen = b && !a ? 8 : 1;
		return Math.hypot(x * sDen - bx * sBang, z * sDen - bz * sBang);
	}

	/** Lời chỉ đường thô: làm tròn 50 khối và một trong tám hướng, không lộ toạ độ. */
	static String duong(double dx, double dz) {
		return "chừng " + Math.max(50, Math.round(Math.hypot(dx, dz) / 50) * 50) + " khối về phía " + huong(dx, dz);
	}

	/** Tám hướng theo la bàn: âm z là bắc, dương x là đông. */
	static String huong(double dx, double dz) {
		String[] ten = {"đông", "đông nam", "nam", "tây nam", "tây", "tây bắc", "bắc", "đông bắc"};
		return ten[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
	}
}
