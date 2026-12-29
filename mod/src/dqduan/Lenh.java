package dqduan;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqchung.TranCao;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Lệnh op "/duan": đặt bảng, thùng, chuông; sửa N; đặt vùng nhà mới. */
final class Lenh {
	private Lenh() {}

	static void dangKy(CommandDispatcher<CommandSourceStack> d) {
		var goc = Commands.literal("duan").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(c -> {
				for (String s : trangThai()) tra(c, s);
				return 1;
			});
		var dat = Commands.literal("dat");
		for (String loai : new String[] {"bang", "thung", "chuong"}) {
			dat.then(Commands.literal(loai)
				.executes(c -> datDangNhin(c, loai))
				.then(Commands.argument("o", BlockPosArgument.blockPos()).executes(c -> dat(c, loai, BlockPosArgument.getLoadedBlockPos(c, "o")))));
		}
		goc.then(dat);
		goc.then(Commands.literal("n").then(Commands.literal("tudong").executes(c -> {
			tra(c, tuDongN());
			return 1;
		})).then(Commands.argument("so", IntegerArgument.integer(2, 10)).executes(c -> {
			tra(c, datN(IntegerArgument.getInteger(c, "so")));
			return 1;
		})));
		var nua = Commands.literal("nua");
		for (String viec : new String[] {"bat", "tat"}) nua.then(Commands.literal(viec).executes(c -> {
			tra(c, datNua(viec.equals("bat")));
			return 1;
		}));
		goc.then(nua);
		goc.then(Commands.literal("vungnha").then(Commands.argument("id", IntegerArgument.integer(0)).executes(c -> {
			tra(c, vungNha(IntegerArgument.getInteger(c, "id")));
			return 1;
		})));
		d.register(goc);
	}

	private static void tra(CommandContext<CommandSourceStack> c, String s) {
		c.getSource().sendSuccess(() -> DqDuan.hien(s, ChatFormatting.YELLOW), true);
	}

	static java.util.List<String> trangThai() {
		int[][] t = So.thanh();
		var dd = So.d.diaDiem;
		return java.util.List.of(
			So.tenChuong() + " · N=" + So.d.n + (So.d.nDat > 0 ? " (chương sau đặt tay " + So.d.nDat + ")" : "") + (So.d.nuaGop && So.d.chuong == 1 ? " · góp một nửa" : "") + (So.coTran() ? " · đang có trần mỗi người" : ""),
			"Góp " + t[0][0] + "/" + t[0][1] + " · Tìm " + t[1][0] + "/" + t[1][1] + " · Chiến tích " + t[2][0] + "/" + t[2][1] + " · Xây " + t[3][0] + "/" + t[3][1] + " · đã mở " + So.d.mo,
			"Bảng " + chu(dd.bang) + " · thùng " + chu(dd.thung) + " · chuông " + chu(dd.chuong) + " · vùng nhà mới #" + So.d.vungNha);
	}

	private static String chu(So.Diem d) {
		return d == null ? "chưa đặt" : d.x + " " + d.y + " " + d.z;
	}

	private static int datDangNhin(CommandContext<CommandSourceStack> c, String loai) throws CommandSyntaxException {
		var p = c.getSource().getPlayerOrException();
		if (!(p.pick(8, 1, false) instanceof BlockHitResult h) || h.getType() == HitResult.Type.MISS) {
			c.getSource().sendFailure(DqDuan.hien("Nhìn vào một khối (gần hơn 8 ô) rồi gõ lại, hoặc gõ kèm toạ độ.", ChatFormatting.RED));
			return 0;
		}
		return dat(c, loai, h.getBlockPos());
	}

	private static int dat(CommandContext<CommandSourceStack> c, String loai, BlockPos pos) {
		var w = c.getSource().getLevel();
		var khoi = w.getBlockState(pos);
		if (loai.equals("chuong") && !(khoi.getBlock() instanceof BellBlock)) {
			c.getSource().sendFailure(DqDuan.hien("Chỗ đó không phải cái chuông.", ChatFormatting.RED));
			return 0;
		}
		if (khoi.isAir()) {
			c.getSource().sendFailure(DqDuan.hien("Chỗ đó không có khối.", ChatFormatting.RED));
			return 0;
		}
		// thùng góp là khối thường: khối chứa được đồ thì phễu, máy thả đẩy vào đó rồi kẹt, vì không ai mở được thùng
		if (loai.equals("thung") && (w.getBlockEntity(pos) instanceof Container || khoi.getBlock() instanceof WorldlyContainerHolder)) {
			c.getSource().sendFailure(DqDuan.hien("Đừng dùng khối chứa đồ (rương, thùng, thùng ủ) làm thùng góp. Đặt một khối thường, ví dụ bàn thợ rèn.", ChatFormatting.RED));
			return 0;
		}
		So.Diem d = new So.Diem();
		d.chieu = So.chieu(w);
		d.x = pos.getX();
		d.y = pos.getY();
		d.z = pos.getZ();
		d.khoi = BuiltInRegistries.BLOCK.getKey(khoi.getBlock()).toString();
		var dd = So.d.diaDiem;
		switch (loai) {
			case "bang" -> {
				Bang.go(c.getSource().getServer(), dd.bang, loai);
				dd.bang = d;
			}
			case "thung" -> {
				Bang.go(c.getSource().getServer(), dd.thung, loai);
				dd.thung = d;
			}
			default -> {
				dd.chuong = d;
				Cau.datChuong(w, pos);
			}
		}
		So.luu();
		Bang.doiChu();
		tra(c, "Đã đặt " + loai + " ở " + chu(d));
		return 1;
	}

	/** Chương đang chạy chỉ đổi số khi chưa ai làm gì; đã làm dở thì số mới dùng từ chương sau. */
	static boolean chuaAiLam() {
		return So.daGop() == 0 && So.d.tim.isEmpty() && So.d.chienTich.isEmpty() && So.d.xayDem == 0;
	}

	static String datN(int so) {
		boolean ngay = chuaAiLam();
		if (ngay) So.d.n = so;
		So.d.nDat = ngay ? 0 : so;
		So.luu();
		Bang.doiChu();
		return ngay ? "N = " + so + ", áp dụng ngay cho chương này. Chương sau tự tính lại."
			: "Đã ghi N = " + so + ". Chương này đang làm dở nên giữ N = " + So.d.n + "; số mới chỉ dùng cho chương sau.";
	}

	/** Bỏ số đặt tay. */
	static String tuDongN() {
		So.d.nDat = 0;
		boolean ngay = chuaAiLam();
		if (ngay) So.d.n = So.nTuTinh();
		So.luu();
		Bang.doiChu();
		return ngay ? "N = " + So.d.n + " (tự tính)." : "Chương sau tự tính N. Chương này giữ N = " + So.d.n + ".";
	}

	static String datNua(boolean bat) {
		if (So.d.chuong != 1 || !chuaAiLam()) return "Chỉ đổi được lúc chương 1 chưa ai làm gì.";
		So.d.nuaGop = bat;
		So.luu();
		Bang.doiChu();
		return bat ? "Chương 1 góp một nửa." : "Chương 1 góp đủ.";
	}

	/** Lưu world/quantri/vungnha.json (cùng dạng quantri-vungbaove.json) cho mod quản trị đọc thêm; id 0 = bỏ. */
	static String vungNha(int id) {
		if (!So.d.mo.contains("vungnha")) return "Chưa mở thưởng vùng nhà (xong chương 2 mới có).";
		So.Xay x = id == 0 ? null : Xay.cua(id);
		if (id != 0 && (x == null || !x.xong)) return "Không có công trình đã khánh thành số " + id + ".";
		So.d.vungNha = id;
		ghiVungNha(x);
		So.luu();
		return x == null ? "Đã bỏ vùng nhà mới." : "Vùng nhà mới: «" + x.ten + "».";
	}

	/** Lúc mở thế giới: sổ có vùng nhà thì ghi lại tệp từ sổ, để tệp hỏng hay mất thì vùng nhà vẫn được bảo vệ. */
	static void ghiLaiVungNha() {
		if (So.d.vungNha == 0) return;
		So.Xay x = Xay.cua(So.d.vungNha);
		if (x != null && x.xong) ghiVungNha(x);
		else DqDuan.LOG.warn("[So] vung nha so {} khong con trong so, giu nguyen vungnha.json", So.d.vungNha);
	}

	/** x null = tệp không có vùng nào. */
	private static void ghiVungNha(So.@Nullable Xay x) {
		JsonArray ds = new JsonArray();
		if (x != null) {
			JsonObject v = new JsonObject();
			v.addProperty("ten", x.ten);
			v.addProperty("chieu", x.chieu);
			v.add("tu", toaDo(x.hop[0], -64, x.hop[2]));
			v.add("den", toaDo(x.hop[3], TranCao.dinhGhi(DqDuan.may), x.hop[5]));
			ds.add(v);
		}
		JsonObject o = new JsonObject();
		o.add("vung", ds);
		// mod quản trị đọc lại tệp sau khi luồng đĩa ghi xong; luồng game không đợi đĩa
		MinecraftServer may = DqDuan.may;
		So.ghiCanh("vungnha.json", o.toString(), () -> may.execute(Cau::docVungNha));
	}

	private static JsonArray toaDo(int x, int y, int z) {
		JsonArray a = new JsonArray();
		a.add(x);
		a.add(y);
		a.add(z);
		return a;
	}
}
