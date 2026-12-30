package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.Instruction;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import net.blay09.mods.hardcorerevival.api.HardcoreRevivalAPI;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Bộ tự kiểm, chỉ có trên server thử (tools/maythu.sh): lệnh console dqchung-tukiem (chạy lúc chưa ai online), kết quả ở log, dòng [Thu].
 * Kèm hai lệnh cho phép thử đồng hồ với người giả Carpet: dqchung-gio và dqchung-treo.
 */
final class TuKiem {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final List<String> NHAT = new ArrayList<>(); // mọi thứ các hàm nghe và hàm lệnh thử đã nhận
	/** Khoá nào đang có hiệu lực ngay trước khi bài gõ lệnh lên mọi khoá; cuối bài so lại. */
	private static final Map<String, Boolean> TRUOC = new TreeMap<>();
	private static int cho;
	private static int dat;
	private static int hong;

	interface Buoc {
		int chay() throws Exception; // trả về số tick đợi trước bước sau
	}

	/** Người giả ghi lại tin được gửi cho mình. */
	private static class Nguoi extends FakePlayer {
		final List<Component> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
		}

		@Override
		public void sendSystemMessage(Component c) {
			tin.add(c);
		}

		String chu() {
			return String.join(" | ", tin.stream().map(Component::getString).toList());
		}
	}

	/** Người giả ăn đòn thật; chết thì chỉ ghi lại. */
	private static final class NguoiDau extends Nguoi {
		boolean chet;

		NguoiDau(ServerLevel w, String ten) {
			super(w, ten);
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel w, DamageSource s) {
			return false;
		}

		@Override
		public void die(DamageSource s) {
			chet = true;
		}
	}

	private TuKiem() {}

	/** Đăng ký một lần lúc nạp mod. */
	static void khoiDong() {
		if (!BAT) return;
		LenhChoi.dang("thu", (p, a) -> NHAT.add("thu:" + Arrays.toString(a)));
		LenhChoi.dang("dq thu", (p, a) -> NHAT.add("dqthu:" + Arrays.toString(a)));
		LenhChoi.dang("thuloi", (p, a) -> {
			throw new IllegalStateException("co y");
		});
		ManHinh.dangKy("thu", (p, nut) -> NHAT.add("bam:" + nut), p -> new Man("thu", "Màn thử")
			.them(Khoi.the("Một thẻ").mau("green").mon("minecraft:oak_log").nut("a", "Nút A").nut(new Nut("b", "Nút B", true)))
			.them(Khoi.thanh("Gỗ", 0.4)).them(Khoi.muc("Một mục")).them(Khoi.dong("Một dòng")).nut("c", "Nút C"));
		SuKien.ngheRaidThang(ai -> {
			throw new IllegalStateException("co y");
		});
		SuKien.ngheRaidThang(ai -> NHAT.add("thang:" + ai.size()));
		SuKien.ngheBossHa((ma, du, dau, raid) -> NHAT.add("boss:" + ma + ":" + du.size() + ":" + dau.size() + ":" + raid));
		SuKien.ngheRaidDoiTrangThai((cu, moi) -> NHAT.add("raid:" + cu + ">" + moi));
		SuKien.ngheSangNgay(n -> NHAT.add("ngay:" + n));
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (cho > 0) {
				cho--;
				return;
			}
			while (cho == 0 && !VIEC.isEmpty()) {
				try {
					cho = VIEC.poll().chay();
				} catch (Throwable e) {
					hong++;
					DqChung.LOG.error("[Thu] HONG: nem loi", e);
				}
			}
		});
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("dqchung-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
			dat = 0;
			hong = 0;
			hen(c.getSource().getServer());
			c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
			return 1;
		}));
		d.register(Commands.literal("dqchung-gio").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			MinecraftServer s = c.getSource().getServer();
			var ds = s.getPlayerList().getPlayers();
			String t = "gio=" + gio(s) + " game=" + s.overworld().getGameTime() + " ngay=" + Ngay.homNay(s) + " nghi=" + DongHo.nghi()
				+ " tocDoGui=" + tocDo(s) + " nguoi=" + ds.size() + " treo=" + ds.stream().filter(TreoMay::dangTreo).count()
				+ " ngayChoi=" + ds.stream().map(p -> p.getGameProfile().name() + ":" + NgayChoi.cua(p.getUUID())).toList();
			c.getSource().sendSuccess(() -> Component.literal(t), false);
			return 1;
		}));
		d.register(Commands.literal("dqchung-treo").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.then(Commands.argument("ten", StringArgument.word()).then(Commands.argument("che", StringArgument.word()).executes(c -> {
				ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgument.getString(c, "ten"));
				if (p == null) return 0;
				String che = StringArgument.getString(c, "che");
				TreoMay.ep(p.getUUID(), che.equals("that") ? null : che.equals("on"));
				c.getSource().sendSuccess(() -> Component.literal("treo " + che + " -> " + TreoMay.dangTreo(p)), false);
				return 1;
			}))));
	}

	// ---------- Khung ----------
	/** Chốt có thật sự được đăng ký lúc mở thế giới này không: các câu dưới chỉ gọi thẳng soat. */
	private static void tranCaoThat(MinecraftServer s) throws IOException {
		int day = s.overworld().getMinY(), dinh = s.overworld().getMaxY();
		Path that = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve(TranCao.TEP);
		String chu = Files.exists(that) ? Files.readString(that) : "khong co tep";
		if (dinh <= TranCao.GOC) {
			kiem("the gioi dang mo o tran goc: khong co tep nho", !Files.exists(that), chu);
			return;
		}
		boolean dung = false;
		if (Files.exists(that)) {
			var o = com.google.gson.JsonParser.parseString(chu).getAsJsonObject().getAsJsonObject(TranCao.KHOA);
			dung = o.get("day").getAsInt() == day && o.get("dinh").getAsInt() == dinh;
		}
		kiem("the gioi dang mo o tran " + dinh + ": chot da nho dung do cao that", dung, chu);
	}

	/** Trần cao: nâng thì nhớ, hạ thì không cho mở, xoá tệp nhớ thì mở lại được. */
	private static void tranCao(MinecraftServer s) throws IOException {
		tranCaoThat(s);
		Path thuMuc = Files.createTempDirectory("trancao"), f = thuMuc.resolve("quantri/tran-cao.json");
		TranCao.soat(f, -64, 319);
		kiem("tran goc: khong ghi gi", !Files.exists(f), "");
		TranCao.soat(f, -64, 1023);
		TranCao.soat(f, -64, 1023);
		kiem("nang len 1023: nho lai", Files.exists(f) && Files.readString(f).contains("1023"), "");
		boolean chan = false;
		try {
			TranCao.soat(f, -64, 319);
		} catch (IllegalStateException e) {
			chan = e.getMessage().contains("1023");
		}
		kiem("ha ve 319: khong cho mo, tep nho giu nguyen", chan && Files.readString(f).contains("1023"), "");
		Files.createDirectories(thuMuc.resolve("datapacks/trancao"));
		boolean chiTat = false;
		try {
			TranCao.soat(f, -64, 319);
		} catch (IllegalStateException e) {
			chiTat = e.getMessage().contains("DataPacks.Disabled") && !e.getMessage().contains("Hay dat lai");
		}
		Files.delete(thuMuc.resolve("datapacks/trancao"));
		Files.delete(thuMuc.resolve("datapacks"));
		kiem("goi con do ma bi tat: loi chi dung cach bat lai", chiTat && Files.readString(f).contains("1023"), "");
		TranCao.soat(f, -64, 2031);
		kiem("nang tiep: nho so moi", Files.readString(f).contains("2031"), "");
		for (String x : List.of("", "{ hong", "{}", "{\"minecraft:overworld\":{\"day\":-64}}")) {
			Files.writeString(f, x);
			boolean dung = false;
			try {
				TranCao.soat(f, -64, 319);
			} catch (IllegalStateException e) {
				dung = Files.readString(f).equals(x);
			}
			kiem("tep nho hong, tran goc: khong cho mo [" + x + "]", dung, "");
		}
		TranCao.soat(f, -64, 1023);
		kiem("tep nho hong, tran cao con do: mo va ghi lai", Files.readString(f).contains("1023"), "");
		Files.delete(f);
		TranCao.soat(f, -64, 319);
		kiem("xoa tep nho: mo lai duoc voi tran goc", !Files.exists(f), "");
		kiem("dinh vung: 319 tro len la khong noc, thap hon giu nguyen", TranCao.dinhVung(318) == 318 && TranCao.dinhVung(319) > 4096 && TranCao.dinhVung(1023) > 4096, "");
		Files.delete(f.getParent());
		Files.delete(thuMuc);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		DqChung.LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static long gio(MinecraftServer s) {
		return s.overworld().getOverworldClockTime();
	}

	/** Tốc độ các đồng hồ trong gói sẽ gửi cho client. */
	private static List<Float> tocDo(MinecraftServer s) {
		return s.clockManager().createFullSyncPacket().clockUpdates().values().stream().map(x -> x.rate()).toList();
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static void ghiXong() throws InterruptedException {
		CountDownLatch l = new CountDownLatch(1);
		Dia.sau(l::countDown);
		if (!l.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("luong dia ket");
	}

	private static List<String> doc(Path f) throws IOException {
		return Files.exists(f) ? Files.readAllLines(f) : List.of();
	}

	// ---------- Các phép thử ----------
	private static void hen(MinecraftServer s) {
		VIEC.add(() -> {
			congTac(s);
			return 0;
		});
		VIEC.add(() -> {
			khoaDangDung(s);
			return 0;
		});
		VIEC.add(() -> {
			treoVaDongHo(s);
			return 0;
		});
		VIEC.add(() -> {
			lenhChoi(s);
			return 0;
		});
		VIEC.add(() -> {
			guc(s);
			return 0;
		});
		VIEC.add(() -> {
			baoGuc(s);
			return 0;
		});
		VIEC.add(() -> {
			manHinh(s);
			return 0;
		});
		VIEC.add(() -> {
			suKien();
			return 0;
		});
		VIEC.add(() -> {
			soDoVaNgayChoi(s);
			return 0;
		});
		VIEC.add(() -> {
			ruongQuy(s);
			return 0;
		});
		VIEC.add(() -> {
			tranCao(s);
			kiem("Discord nhan dung hai dia chi webhook", Discord.hopLe("https://discord.com/api/webhooks/1/a") && Discord.hopLe("https://discordapp.com/api/webhooks/1/a"), "");
			kiem("Discord tu choi dia chi la", !Discord.hopLe(null) && !Discord.hopLe("") && !Discord.hopLe("http://discord.com/api/webhooks/1/a")
				&& !Discord.hopLe("https://discord.com.ke.gian/api/webhooks/1/a") && !Discord.hopLe("https://vi.du/api/webhooks/1/a"), "");
			JsonObject o = JsonParser.parseString(Discord.than("@everyone " + "x".repeat(3000))).getAsJsonObject();
			kiem("Discord allowed_mentions rong, cat 2000 ky tu", o.getAsJsonObject("allowed_mentions").getAsJsonArray("parse").isEmpty() && o.get("content").getAsString().length() == 2000, o.getAsJsonObject("allowed_mentions"));
			return 0;
		});
		VIEC.add(() -> {
			congThuc(s);
			return 0;
		});
		boolean[] giuTam = new boolean[1];
		VIEC.add(() -> {
			giuTam[0] = s.overworld().setChunkForced(0, 0, true); // chưa ai online: không giữ chunk thì hỏi đồ rơi quanh đó không ra món nào
			return 60;
		});
		VIEC.add(() -> {
			try {
				namCham(s);
			} finally {
				if (giuTam[0]) s.overworld().setChunkForced(0, 0, false); // server thử đã giữ sẵn chunk này thì trả nguyên: bộ chạy sau (dqtoiuu) cần nó
			}
			return 0;
		});
		VIEC.add(() -> {
			var khoa = Class.forName("com.serilum.stackrefill_common_fabric.config.ConfigHandler").getField("refillAfterDroppingLastItem");
			kiem("Stack Refill: nem mon cuoi thi tay khong tu day lai", !khoa.getBoolean(null), khoa.get(null));
			return 0;
		});
		VIEC.add(() -> {
			chupGanCongTrinh(s);
			return 0;
		});
		VIEC.add(() -> {
			doTre(s);
			return 0;
		});
		dongHoThat(s);
		VIEC.add(() -> {
			List<String> lech = TRUOC.keySet().stream().filter(k -> CongTac.bat(k) != TRUOC.get(k)).toList();
			kiem("sau bai, moi khoa ve trang thai cu", !TRUOC.isEmpty() && lech.isEmpty(), TRUOC.size() + " khoa, lech " + lech);
			DqChung.LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
			return 0;
		});
	}

	private static void congTac(MinecraftServer s) throws Exception {
		Path f = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri/congtac.json");
		kiem("thieu khoa thi bat", CongTac.bat("thu") && CongTac.bat("thu.con"), "");
		kiem("muc cu chua dat thi bat, muc tat san thi tat", CongTac.macDinh("g2") && CongTac.macDinh("rune") && !CongTac.macDinh("bandomo"), "");
		kiem("khoa ten quan tri chi bat san o ban rieng", CongTac.macDinh("khoaten") == Ban.rieng(), "rieng=" + Ban.rieng());
		List<String> batSan = CongTac.KHOA.stream().filter(CongTac::macDinh).toList();
		kiem("muc them tu 1.5 chua dat thi tat (chi 28 muc cu, congthuc, gioihanlenh va khoa ten ban rieng bat san)", batSan.size() == 30 + (Ban.rieng() ? 1 : 0) && !CongTac.macDinh("boss15.choang") && !CongTac.macDinh("boss15.ngaunhien") && !CongTac.macDinh("boss15.pha") && !CongTac.macDinh("thoiquen"), batSan);
		CongTac.dat("thu", false);
		kiem("cha tat thi con tat", !CongTac.bat("thu") && !CongTac.bat("thu.con"), "");
		CongTac.dat("thu", true);
		CongTac.dat("thu.con", false);
		kiem("con tat rieng, cha van bat", CongTac.bat("thu") && !CongTac.bat("thu.con"), "");
		ghiXong();
		CongTac.mo(s);
		kiem("luu va doc lai duoc", !CongTac.bat("thu.con") && Files.readString(f).contains("\"thu.con\":false") && !Files.exists(f.resolveSibling("congtac.json.tmp")), Files.readString(f));
		lenhMc(s, "congtac g3 tat");
		kiem("lenh /congtac g3 tat", !CongTac.bat("g3") && !CongTac.bat("g3.danhtiep"), "");
		lenhMc(s, "congtac g3 bat");
		lenhMc(s, "congtac khoala tat");
		kiem("lenh /congtac bat lai, khoa la bi tu choi", CongTac.bat("g3.danhtiep") && CongTac.bat("khoala"), "");
		ghiXong();
		Files.writeString(f, "{hong");
		CongTac.mo(s);
		kiem("tep hong: coi nhu bat het, giu ban .hong", CongTac.bat("thu.con") && Files.exists(f.resolveSibling("congtac.json.hong")), "");
	}

	/** Mọi khoá mod nhà đang đọc phải có nhánh lệnh: thiếu trong KHOA thì op không tắt được trong game. */
	private static void khoaDangDung(MinecraftServer s) throws IOException {
		Set<String> dung = new TreeSet<>();
		List<String> mod = new ArrayList<>();
		for (var m : FabricLoader.getInstance().getAllMods()) {
			String id = m.getMetadata().getId();
			if (!id.equals("the-darkness") && !id.startsWith("dq") && !id.equals("quantri")) continue; // từ 1.4.0 mọi mod nhà nằm trong một jar
			mod.add(id);
			for (Path goc : m.getRootPaths()) try (var ds = Files.walk(goc)) {
				for (Path f : ds.filter(x -> x.toString().endsWith(".class")).toList()) khoaTrong(Files.readAllBytes(f), dung);
			}
		}
		List<String> thieu = dung.stream().filter(k -> !CongTac.KHOA.contains(k)).toList();
		kiem("moi khoa CongTac.bat cua mod nha deu co trong KHOA", dung.contains("g7") && thieu.isEmpty(), "mod " + mod + ", " + dung.size() + " khoa, thieu " + thieu);
		Set<String> tatCa = new TreeSet<>(CongTac.KHOA);
		tatCa.addAll(dung);
		List<String> loi = new ArrayList<>();
		TRUOC.clear();
		for (String k : tatCa) TRUOC.put(k, CongTac.bat(k));
		TreeMap<String, Boolean> cu = new TreeMap<>();
		for (String k : tatCa) { // gõ lệnh thật, không gọi CongTac.dat
			cu.put(k, CongTac.bat(k)); // khoá cha đứng trước và vừa được bật, nên đây là trạng thái của riêng khoá này
			lenhMc(s, "congtac " + k + " tat");
			boolean daTat = !CongTac.bat(k);
			lenhMc(s, "congtac " + k + " bat");
			if (!daTat || !CongTac.bat(k)) loi.add(k);
		}
		kiem("lenh /congtac <khoa> tat|bat chay duoc voi tung khoa", loi.isEmpty(), tatCa.size() + " khoa, hong " + loi);
		cu.forEach((k, b) -> lenhMc(s, "congtac " + k + (b ? " bat" : " tat"))); // không để lại các hệ đang ngủ ở trạng thái bật cho bài sau
		List<String> bang = lenhNghe(s, "congtac");
		List<String> sot = tatCa.stream().filter(k -> bang.stream().noneMatch(d -> d.startsWith(k + ": "))).toList();
		kiem("/congtac liet ke du khoa", sot.isEmpty(), bang.size() + " dong, sot " + sot);
	}

	/** Chuỗi truyền vào CongTac.bat trong một lớp; truyền biến thì ghi "?lớp" để bài trên trượt và có người xem lại. */
	private static void khoaTrong(byte[] lop, Set<String> ra) {
		var cm = ClassFile.of().parse(lop);
		String ten = cm.thisClass().asInternalName();
		if (ten.equals("dqchung/CongTac") || ten.equals("dq2nen/Bat") || ten.substring(ten.lastIndexOf('/') + 1).startsWith("TuKiem")) return; // bài thử dùng khoá giả
		for (var pt : cm.methods()) pt.code().ifPresent(ma -> {
			String chuoi = null;
			for (var x : ma) {
				if (x instanceof InvokeInstruction g && g.owner().asInternalName().equals("dqchung/CongTac") && g.name().equalsString("bat"))
					ra.add(chuoi != null ? chuoi : "?" + ten);
				if (x instanceof Instruction) chuoi = x instanceof ConstantInstruction h && h.constantValue() instanceof String t ? t : null;
			}
		});
	}

	/** Chạy lệnh ở console và trả về các dòng nó in ra. */
	private static List<String> lenhNghe(MinecraftServer s, String lenh) {
		List<String> dong = new ArrayList<>();
		CommandSource nghe = new CommandSource() {
			@Override
			public void sendSystemMessage(Component c) {
				dong.add(c.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(nghe), lenh);
		return dong;
	}

	private static void treoVaDongHo(MinecraftServer s) {
		kiem("homNay = floorDiv(gio, 24000)", Ngay.homNay(s) == Math.floorDiv(gio(s), 24000L), Ngay.homNay(s) + " / " + gio(s));
		Nguoi a = new Nguoi(s.overworld(), "ThuA");
		Nguoi b = new Nguoi(s.overworld(), "ThuB");
		kiem("vua thao tac thi khong treo", !TreoMay.dangTreo(a), "");
		TreoMay.ep(a.getUUID(), true);
		kiem("ep treo", TreoMay.dangTreo(a), "");
		kiem("khong ai online thi dung", DongHo.tinh(List.of(), 1000) && DongHo.tinh(List.of(), 14000), "");
		kiem("mot nguoi dang choi thi chay", !DongHo.tinh(List.of(b), 1000) && !DongHo.tinh(List.of(b), 14000), "");
		kiem("treo giua ngay thi dung", DongHo.tinh(List.of(a), 0) && DongHo.tinh(List.of(a), 12999) && DongHo.tinh(List.of(a), 24000), "");
		kiem("treo ban dem thi chay toi sang", !DongHo.tinh(List.of(a), 13000) && !DongHo.tinh(List.of(a), 23999), "");
		kiem("mot treo mot choi thi chay", !DongHo.tinh(List.of(a, b), 1000), "");
		TreoMay.ep(a.getUUID(), false);
		kiem("ep khong treo", !TreoMay.dangTreo(a), "");
		TreoMay.ep(a.getUUID(), null);
		kiem("bo ep thi do that", !TreoMay.dangTreo(a), "");
	}

	private static void lenhChoi(MinecraftServer s) {
		Nguoi p = new Nguoi(s.overworld(), "ThuLenh");
		NHAT.clear();
		kiem("co(): lenh trong bang", LenhChoi.co("thu a") && LenhChoi.co("/dq thu x") && !LenhChoi.co("dq khac") && !LenhChoi.co("dq") && !LenhChoi.co("tp a") && !LenhChoi.co(""), "");
		kiem("chay(): tach tham so", LenhChoi.chay(p, "/thu a  b") && LenhChoi.chay(p, "dq thu c") && NHAT.equals(List.of("thu:[a, b]", "dqthu:[c]")), NHAT);
		NHAT.clear();
		var nguon = p.createCommandSourceStack();
		s.getCommands().performPrefixedCommand(nguon, "thu x y");
		s.getCommands().performPrefixedCommand(nguon, "dq thu z");
		kiem("nguoi khong op chay duoc qua Brigadier", NHAT.equals(List.of("thu:[x, y]", "dqthu:[z]")) && !s.getPlayerList().isOp(p.nameAndId()), NHAT);
		kiem("ham loi: bao nguoi choi, khong nem ra ngoai", LenhChoi.chay(p, "thuloi") && p.chu().contains("Lệnh bị lỗi"), p.chu());
		kiem("goi y co ten lenh, khong co dq", LenhChoi.goiY().contains("thu") && !LenhChoi.goiY().contains("dq"), LenhChoi.goiY());
	}

	/** Một đòn đủ chết: "guc", "chet" hoặc "song". */
	private static String donChet(ServerLevel w, DamageSource nguon, boolean totem) {
		NguoiDau p = new NguoiDau(w, "ThuGuc");
		p.setPos(0, 300, 0);
		if (totem) p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		p.hurtServer(w, nguon, 1000);
		return Guc.dangGuc(p) ? "guc" : p.chet ? "chet" : "song" + (p.getOffhandItem().isEmpty() ? "" : " con totem");
	}

	/** Trạng thái gục của mod Hardcore Revival, và cauhinh/hardcorerevival-common.toml có ăn thật không. */
	private static void guc(MinecraftServer s) {
		ServerLevel w = s.overworld();
		if (!FabricLoader.getInstance().isModLoaded("hardcorerevival")) {
			kiem("may thu co mod hardcorerevival", false, "");
			return;
		}
		NguoiDau p = new NguoiDau(w, "ThuGuc");
		kiem("dang khoe thi khong guc", !Guc.dangGuc(p), "");
		kiem("mod danh guc thi biet, con isAlive", Guc.ep(p, true) && Guc.dangGuc(p) && p.isAlive(), "");
		NHAT.clear();
		boolean nhan = LenhChoi.chay(p, "thu a") && LenhChoi.chay(p, "dq thu b");
		kiem("dang guc: lenh va nut khong chay, co cau bao", nhan && NHAT.isEmpty() && p.chu().contains(Guc.CHUA_DUNG), NHAT + " " + p.chu());
		s.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "thu c");
		kiem("dang guc: lenh go cua nguoi thuong bi chan", NHAT.isEmpty(), NHAT);
		kiem("cau hinh: 60 giay moi chet han, khong vien sang", HardcoreRevivalAPI.getKnockoutTicksLeft(p) == 1200 && !p.hasGlowingTag(), HardcoreRevivalAPI.getKnockoutTicksLeft(p));
		kiem("cau hinh: dang guc khong bi dua di", !p.teleportTo(w, 50, 300, 50, Set.<Relative>of(), 0, 0, true) && p.getX() != 50, p.position());
		p.getFoodData().setFoodLevel(17);
		HardcoreRevivalAPI.wakeup(p, true); // như được bạn cứu
		kiem("cau hinh: cuu day con 8 mau, khong doi, khong hieu ung xau", !Guc.dangGuc(p) && p.getHealth() == 8 && p.getFoodData().getFoodLevel() == 17 && p.getActiveEffects().isEmpty(),
			p.getHealth() + " mau, no " + p.getFoodData().getFoodLevel() + ", " + p.getActiveEffects());
		kiem("day roi thi lenh chay lai", LenhChoi.chay(p, "thu d") && NHAT.equals(List.of("thu:[d]")), NHAT);
		Guc.ep(p, true);
		p.setHealth(0);
		kiem("het gio, dang chet that thi khong phai dang guc", !Guc.dangGuc(p) && HardcoreRevivalAPI.isKnockedOut(p), "");
		var nguon = w.damageSources();
		String thuong = donChet(w, nguon.generic(), false), lava = donChet(w, nguon.lava(), false), vuc = donChet(w, nguon.fellOutOfWorld(), false), totem = donChet(w, nguon.generic(), true);
		kiem("don thuong thi guc; dung nham, roi khoi day the gioi thi chet luon", thuong.equals("guc") && lava.equals("chet") && vuc.equals("chet"), thuong + ", " + lava + ", " + vuc);
		kiem("totem van cuu nhu goc va bi tieu", totem.equals("song"), totem);
		var ds = s.getPlayerList().getPlayers();
		ds.add(p); // như chỉ có một người trên mạng
		try {
			kiem("choi mot minh thi chet luon, khong phai nam cho", ds.size() == 1 && donChet(w, nguon.generic(), false).equals("chet"), ds.size() + " nguoi");
		} finally {
			ds.remove(p);
		}
	}

	/** Có người gục thì cả nhóm biết: ai, bao xa, hướng nào. */
	private static void baoGuc(MinecraftServer s) {
		ServerLevel w = s.overworld();
		NguoiDau p = new NguoiDau(w, "ThuGuc");
		p.setPos(0, 300, 0);
		Nguoi gan = new Nguoi(w, "ThuGan"), xa = new Nguoi(w, "ThuXa"), khac = new Nguoi(s.getLevel(net.minecraft.world.level.Level.NETHER), "ThuKhac");
		NguoiDau cungGuc = new NguoiDau(w, "ThuCung");
		gan.setPos(-30, 300, 40);
		xa.setPos(0, 300, 200);
		khac.setPos(0, 300, 0);
		cungGuc.setPos(300, 300, 0);
		List<ServerPlayer> ds = List.of(p, gan, xa, khac, cungGuc);
		Guc.bao(ds);
		kiem("chua ai guc: khong ai nhan gi", gan.tin.isEmpty() && xa.tin.isEmpty(), gan.chu());
		Guc.ep(cungGuc, true);
		Guc.bao(ds);
		for (ServerPlayer q : ds) ((Nguoi) q).tin.clear();
		Guc.ep(p, true);
		Guc.bao(ds);
		kiem("co nguoi guc o gan: ten, so khoi, huong, giay con lai", gan.chu().equals("⚠ ThuGuc vừa gục, cách bạn 50 khối về phía đông bắc. Tới sát, nhìn vào người nằm, giữ chuột phải 2 giây để đỡ dậy (còn 60 giây)."), gan.chu());
		boolean coLenh = LenhChoi.co("dq toi");
		String bam = String.valueOf(xa.tin.stream().flatMap(c -> c.getSiblings().stream()).map(c -> c.getStyle().getClickEvent()).toList());
		kiem("o xa hoac khac the gioi: mot dong kem nut Toi cuu", coLenh && xa.chu().equals("⚠ ThuGuc vừa gục ở xa. [Tới cứu]") && khac.chu().equals(xa.chu()) && bam.contains("/dq toi ThuGuc"), xa.chu() + " | " + khac.chu() + " | " + bam);
		kiem("nguoi nhan cung dang guc thi khong co nut", cungGuc.chu().equals("⚠ ThuGuc vừa gục ở xa."), cungGuc.chu());
		kiem("khong bao cho chinh nguoi guc, moi dong mang qt:hien", p.tin.isEmpty() && ds.stream().flatMap(q -> ((Nguoi) q).tin.stream()).allMatch(c -> "qt:hien".equals(c.getStyle().getInsertion())), p.chu());
		Guc.bao(ds);
		LongSupplier dem = () -> gan.tin.stream().filter(c -> c.getString().contains("ThuGuc")).count(); // người kia cũng ra vào sổ
		kiem("van dang guc: khong nhac lai", dem.getAsLong() == 1 && xa.tin.size() == 1, dem.getAsLong() + " " + xa.tin.size());
		Guc.ep(p, false);
		Guc.bao(ds);
		Guc.ep(p, true);
		Guc.bao(ds);
		kiem("day roi guc nua thi bao lai", dem.getAsLong() == 2, dem.getAsLong());
		Guc.bao(List.of(gan, xa, khac));
		Guc.bao(ds);
		kiem("thoat luc dang guc roi vao lai thi bao lai", dem.getAsLong() == 3, dem.getAsLong());
		p.setHealth(0);
		Guc.bao(ds);
		p.setHealth(1);
		Guc.bao(ds);
		kiem("chet han thi ra khoi so", dem.getAsLong() == 4, dem.getAsLong());
		Guc.bao(List.of()); // trả sổ trống
		StringBuilder h = new StringBuilder();
		int[][] o = {{0, -9}, {9, -9}, {9, 0}, {9, 9}, {0, 9}, {-9, 9}, {-9, 0}, {-9, -9}};
		for (int[] x : o) {
			gan.setPos(x[0], 300, x[1]);
			h.append(Guc.huong(p, gan)).append(", ");
		}
		gan.setPos(1, 280, 0);
		kiem("tam huong va tren duoi", h.toString().equals("bắc, đông bắc, đông, đông nam, nam, tây nam, tây, tây bắc, ") && Guc.huong(p, gan).equals("dưới") && Guc.huong(gan, p).equals("trên"), h + Guc.huong(p, gan));
	}

	private static void manHinh(MinecraftServer s) {
		Nguoi p = new Nguoi(s.overworld(), "ThuMan");
		NHAT.clear();
		kiem("chua gui man thi khong bam duoc", !ManHinh.bam(p, "thu", "a"), "");
		kiem("mo() man da dang ky", ManHinh.mo(p, "thu") && !ManHinh.mo(p, "khongco"), "");
		List<Component> tin = List.copyOf(p.tin);
		kiem("khong co kenh dq:man thi in ra chat", tin.size() == 6, p.chu());
		kiem("moi dong chat mang qt:hien", tin.stream().allMatch(c -> "qt:hien".equals(c.getStyle().getInsertion())), tin.size());
		kiem("thanh tien do bang chu", p.chu().contains("Gỗ [■■■■□□□□□□] 40%"), p.chu());
		List<String> bam = tin.stream().flatMap(c -> c.getSiblings().stream()).map(c -> c.getStyle().getClickEvent())
			.filter(e -> e instanceof ClickEvent.RunCommand).map(e -> ((ClickEvent.RunCommand) e).command()).toList();
		kiem("chu bam duoc; nut mo thi khong", bam.equals(List.of("/dq bam thu a", "/dq bam thu c")), bam);
		kiem("nut hop le", ManHinh.bam(p, "thu", "a") && ManHinh.bam(p, "thu", "c") && NHAT.equals(List.of("bam:a", "bam:c")), NHAT);
		NHAT.clear();
		kiem("nut mo, id la, man la: bo", !ManHinh.bam(p, "thu", "b") && !ManHinh.bam(p, "thu", "zzz") && !ManHinh.bam(p, "khac", "a") && NHAT.isEmpty(), NHAT);
		ManHinh.quen(p.getUUID());
		ManHinh.mo(p, "thu");
		s.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "dq bam thu a");
		kiem("chu bam duoc chay ham nut", NHAT.equals(List.of("bam:a")), NHAT);
		p.tin.clear();
		LenhChoi.chay(p, "dq bam thu zzz");
		kiem("nut cu thi bao", p.chu().contains("Nút này cũ rồi"), p.chu());

		UUID id = UUID.randomUUID();
		int qua = 0;
		for (int i = 0; i < 12; i++) if (ManHinh.choQua(id, 5000 + i)) qua++;
		kiem("toi da 5 goi moi giay", qua == 5 && ManHinh.choQua(id, 6001), qua);

		NHAT.clear();
		ManHinh.quen(p.getUUID());
		ManHinh.nhanBam(p, "{hong");
		ManHinh.nhanBam(p, "{\"v\":1,\"ma\":\"thu\"}");
		ManHinh.nhanBam(p, "{\"v\":2,\"ma\":\"thu\",\"nut\":\"a\"}");
		ManHinh.nhanBam(p, "{\"v\":1,\"ma\":\"thu\",\"nut\":\"zzz\"}");
		kiem("goi dq:bam sai dang, id la: bo", NHAT.isEmpty(), NHAT);
		ManHinh.quen(p.getUUID()); // xoá nhịp đếm; quen() cũng quên màn đã gửi nên gửi lại
		ManHinh.mo(p, "thu");
		for (int i = 0; i < 9; i++) ManHinh.nhanBam(p, "{\"v\":1,\"ma\":\"thu\",\"nut\":\"a\"}");
		kiem("goi dq:bam dung: nhan 5 trong 9", NHAT.size() == 5, NHAT.size());

		JsonObject o = JsonParser.parseString(new Man("thu", "T").them(Khoi.thanh("G", 7)).nut("c", "C").json()).getAsJsonObject();
		kiem("JSON man dung dang", o.get("v").getAsInt() == 1 && o.get("ma").getAsString().equals("thu") && o.getAsJsonArray("khoi").get(0).getAsJsonObject().get("tyLe").getAsDouble() == 1
			&& o.getAsJsonArray("nut").get(0).getAsJsonObject().get("id").getAsString().equals("c"), o);
		var buf = Unpooled.buffer();
		ManHinh.GoiMan.CODEC.encode(buf, new ManHinh.GoiMan("{\"chu\":\"tiếng Việt\"}"));
		kiem("ma hoa goi dq:man", ManHinh.GoiMan.CODEC.decode(buf).json().equals("{\"chu\":\"tiếng Việt\"}") && !buf.isReadable(), ManHinh.GoiMan.TYPE.id());
		boolean chan = false;
		try {
			ManHinh.GoiBam.CODEC.encode(Unpooled.buffer(), new ManHinh.GoiBam("x".repeat(256)));
		} catch (RuntimeException e) {
			chan = true;
		}
		kiem("goi client toi da 255 ky tu", chan, ManHinh.GoiBam.TYPE.id() + " " + ManHinh.GoiMo.TYPE.id());
		boolean loi = false;
		try {
			new Nut("co dau cach", "x");
		} catch (IllegalArgumentException e) {
			loi = true;
		}
		kiem("id nut co dau cach bi tu choi", loi, "");
	}

	private static void suKien() {
		NHAT.clear();
		SuKien.raidThang(Set.of(UUID.randomUUID()));
		kiem("mot ham nghe loi khong chan ham sau", NHAT.equals(List.of("thang:1")), NHAT);
		NHAT.clear();
		SuKien.bossHa("moc", Set.of(UUID.randomUUID(), UUID.randomUUID()), Set.of(), true);
		kiem("bossHa du tham so", NHAT.equals(List.of("boss:moc:2:0:true")), NHAT);
		NHAT.clear();
		var cu = SuKien.trangThaiRaid();
		SuKien.napTrangThaiRaid(SuKien.TrangThaiRaid.SANG);
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.SANG);
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.BAO);
		kiem("raid chi bao khi doi; nap so thi khong bao", NHAT.equals(List.of("raid:SANG>BAO")) && SuKien.trangThaiRaid() == SuKien.TrangThaiRaid.BAO, NHAT);
		SuKien.napTrangThaiRaid(cu);
	}

	/** Rương đổ đồ cho một người (đúng hàm Lootr và game gốc cùng gọi) thì sổ đo có dòng nguồn "ruong"; phễu (không ai mở) thì không. */
	private static void ruongQuy(MinecraftServer s) throws Exception {
		ServerLevel w = s.overworld();
		Path f = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri/sodo.jsonl");
		Nguoi a = new Nguoi(w, "ThuRuong");
		var bang = net.minecraft.world.level.storage.loot.LootTable.lootTable()
			.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.DIAMOND)))
			.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.BREAD)))
			.build();
		for (boolean coNguoi : new boolean[] {true, false}) {
			var b = new net.minecraft.world.level.storage.loot.LootParams.Builder(w)
				.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, a.position());
			if (coNguoi) b.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, a);
			bang.fill(new net.minecraft.world.SimpleContainer(27), b.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST), 1L);
		}
		Dia.sau(SoDo::xa);
		ghiXong();
		List<String> d = doc(f).stream().filter(x -> x.contains("\"nguon\":\"ruong\"") && x.contains(a.getStringUUID())).toList();
		kiem("so do: ruong ra mon quy ghi nguon ruong dung mot dong, banh mi khong ghi", d.size() == 1 && d.getFirst().contains("minecraft:diamond") && d.getFirst().contains("\"so\":1"), d);
	}

	private static void soDoVaNgayChoi(MinecraftServer s) throws Exception {
		Path goc = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri");
		Path f = goc.resolve("sodo.jsonl");
		ghiXong();
		Files.writeString(f, "{\"cut", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
		UUID id = UUID.randomUUID();
		SoDo.ghi("thu", id, Map.of("nguon", "quai", "so", 2, "ai2", List.of(id)));
		Dia.sau(SoDo::xa);
		ghiXong();
		List<String> d = doc(f);
		JsonObject o = JsonParser.parseString(d.getLast()).getAsJsonObject();
		kiem("so do: dong moi khong dinh dong cut", o.get("su").getAsString().equals("thu") && o.get("ai").getAsString().equals(id.toString()) && o.get("so").getAsInt() == 2
			&& o.get("ngay").getAsLong() == Ngay.homNay(s) && o.get("t").getAsLong() > 0, d.getLast());
		CongTac.dat("sodo", false);
		int n = d.size();
		SoDo.ghi("thu", id, null);
		Dia.sau(SoDo::xa);
		ghiXong();
		kiem("tat cong tac sodo thi khong ghi", doc(f).size() == n, n);
		CongTac.dat("sodo", true);

		Path tam = Files.createTempDirectory("thu-stats");
		UUID x = UUID.randomUUID();
		UUID y = UUID.randomUUID();
		Files.writeString(tam.resolve(x + ".json"), "{\"stats\":{\"minecraft:custom\":{\"minecraft:play_time\":345600}}}"); // 4,8 giờ
		Files.writeString(tam.resolve(y + ".json"), "{\"stats\":{\"minecraft:custom\":{\"minecraft:play_time\":23999}}}");
		Files.writeString(tam.resolve("hong.json"), "{");
		var q = NgayChoi.quyDoi(tam);
		kiem("quy doi floor(3 x gio): 4,8 gio = 14, 19,99 phut = 0", q.size() == 2 && q.get(x) == 14 && q.get(y) == 0, q);

		Nguoi a = new Nguoi(s.overworld(), "ThuNgayA");
		Nguoi b = new Nguoi(s.overworld(), "ThuNgayB");
		TreoMay.ep(b.getUUID(), true);
		NgayChoi.congNgay(List.of(a, b));
		NgayChoi.congNgay(List.of(a, b));
		TreoMay.ep(b.getUUID(), null);
		ghiXong();
		String so = Files.readString(goc.resolve("ngaychoi.json"));
		kiem("ngay co mat: nguoi choi +1 moi ngay, nguoi treo khong", NgayChoi.cua(a.getUUID()) == 2 && NgayChoi.cua(b.getUUID()) == 0
			&& so.contains(a.getUUID() + "\":2") && !so.contains(b.getUUID().toString()), so);
	}

	/** Công tắc "congthuc": người giả mới vào biết mọi công thức; tắt thì không; trao lần hai không gửi gì. */
	private static void congThuc(MinecraftServer s) {
		var ds = s.getRecipeManager().getRecipes();
		boolean cu = CongTac.bat("congthuc");
		CongTac.dat("congthuc", false);
		Nguoi a = new Nguoi(s.overworld(), "ThuCongThucA");
		CongThuc.vao(a);
		long coA = ds.stream().filter(x -> a.getRecipeBook().contains(x.id())).count();
		kiem("cong thuc: cong tac tat thi nguoi moi vao khong duoc trao", coA == 0, coA);
		CongTac.dat("congthuc", true);
		Nguoi b = new Nguoi(s.overworld(), "ThuCongThucB");
		CongThuc.vao(b);
		long coB = ds.stream().filter(x -> b.getRecipeBook().contains(x.id())).count();
		kiem("cong thuc: nguoi vua vao biet du cong thuc cua server", !ds.isEmpty() && coB == ds.size(), coB + " / " + ds.size());
		int them = CongThuc.trao(b);
		kiem("cong thuc: trao lan hai khong gui gi them", them == 0, them);
		CongThuc.Goi goi = CongThuc.doGoi(s); // mã hoá thật bằng registry của server, trong ngữ cảnh một kết nối trống
		kiem("cong thuc: goi ca so ma hoa duoc, moi goi khong qua 2000000 byte, chot an toan mo",
			goi.muc() > 0 && goi.byteThem() <= CongThuc.TOI_DA_BYTE && goi.byteCaiDat() <= CongThuc.TOI_DA_BYTE && CongThuc.anToan(),
			ds.size() + " cong thuc, " + goi.muc() + " muc, goi them " + goi.byteThem() + " byte, goi cai dat " + goi.byteCaiDat() + " byte");
		CongTac.dat("congthuc", cu);
	}

	/** Nam châm trong túi và trong ba lô: đồ tự ném thì nằm yên, đồ khác (quái rơi, người khác ném, rơi lúc chết) vẫn hút như trước. */
	private static void namCham(MinecraftServer s) throws Exception {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "ThuNamChamA"), b = new Nguoi(w, "ThuNamChamB");
		a.setPos(4.5, 300, 8.5);
		b.setPos(4.5, 300, 10.5); // hai người không đứng trùng khít nhau: bùa nam châm nhận ra chủ bằng chỗ mắt
		List<ItemEntity> ds = new ArrayList<>();
		try {
			ItemEntity tuNem = a.drop(new ItemStack(Items.STICK), true, Prediction.SERVER_ONLY);
			ItemEntity nguoiKhac = b.drop(new ItemStack(Items.STICK), true, Prediction.SERVER_ONLY);
			ItemEntity rot = a.drop(new ItemStack(Items.STICK), false, Prediction.SERVER_ONLY); // rơi lúc chết, tràn túi: không có tên người ném
			ds.addAll(List.of(tuNem, nguoiKhac, rot));
			ItemEntity dong = new ItemEntity(w, 12.5, 300, 8.5, new ItemStack(Items.WHEAT, 30)), it = a.drop(new ItemStack(Items.WHEAT, 5), true, Prediction.SERVER_ONLY);
			var gop = ItemEntity.class.getDeclaredMethod("merge", ItemEntity.class, ItemStack.class, ItemEntity.class, ItemStack.class);
			gop.setAccessible(true);
			gop.invoke(null, dong, dong.getItem(), it, it.getItem());
			kiem("nem vao dong co san: ca chong van la do minh nem", dong.getItem().getCount() == 35 && DoNem.cuaMinh(dong, a) && !DoNem.cuaMinh(dong, b), dong.getItem());
			it.discard();
			kiem("nem do: con du 40 nhip cho nhat", ds.stream().allMatch(ItemEntity::hasPickUpDelay) && DoNem.cuaMinh(tuNem, a) && !DoNem.cuaMinh(nguoiKhac, a) && !DoNem.cuaMinh(rot, a), "");
			for (ItemEntity e : ds) {
				w.addFreshEntity(e); // người giả của Fabric không thả vào thế giới; đã có sẵn thì game bỏ qua
				e.setNoPickUpDelay();
				e.setPos(8.5, 300, 8.5);
				e.setDeltaMovement(Vec3.ZERO);
			}
			ItemStack loi = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("relics_artifacts:magnet_core")));
			a.getInventory().setItem(20, loi);
			Class.forName("net.xsoras.relicsartifacts.item.MagnetCoreItem").getMethod("onPlayerTick", Player.class).invoke(null, a);
			kiem("Magnet Core: khong keo lai do minh tu nem", !loi.isEmpty() && tuNem.getDeltaMovement().equals(Vec3.ZERO), loi + " " + tuNem.getDeltaMovement());
			kiem("Magnet Core: van keo do nguoi khac nem va do rot", nguoiKhac.getDeltaMovement().x < -0.1 && rot.getDeltaMovement().x < -0.1, nguoiKhac.getDeltaMovement() + " " + rot.getDeltaMovement());

			for (ItemEntity e : ds) e.setDeltaMovement(Vec3.ZERO);
			ItemStack bua = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("arcananovum:magnetism_charm")));
			var chu = bua.getItem().getClass().getDeclaredField("this$0");
			chu.setAccessible(true);
			Object loaiBua = chu.get(bua.getItem());
			loaiBua.getClass().getMethod("initializeArcanaTag", ItemStack.class).invoke(loaiBua, bua);
			var hutBua = loaiBua.getClass().getDeclaredMethod("passiveSuck", ServerLevel.class, ItemStack.class, AABB.class, AABB.class, Vec3.class);
			hutBua.setAccessible(true);
			hutBua.invoke(loaiBua, w, bua, new AABB(a.getEyePosition(), a.getEyePosition()).inflate(8), null, a.getEyePosition());
			kiem("Charm of Magnetism: khong keo lai do minh tu nem", tuNem.getDeltaMovement().equals(Vec3.ZERO), tuNem.getDeltaMovement());
			kiem("Charm of Magnetism: van keo do nguoi khac nem va do rot", nguoiKhac.getDeltaMovement().x < -0.1 && rot.getDeltaMovement().x < -0.1, nguoiKhac.getDeltaMovement() + " " + rot.getDeltaMovement());
			hutBua.invoke(loaiBua, w, bua, new AABB(new Vec3(4.5, 299, 8.5), new Vec3(4.5, 299, 8.5)).inflate(8), null, new Vec3(4.5, 299, 8.5));
			kiem("Charm of Magnetism dat o bia da: van hut do nem vao", tuNem.getDeltaMovement().x < -0.1, tuNem.getDeltaMovement());

			String goi = "com.tiviacz.travelersbackpack.inventory.";
			Class<?> balo = Class.forName(goi + "BackpackWrapper"), moKieu = Class.forName(goi + "OpenContext"), nam = Class.forName(goi + "upgrades.magnet.MagnetUpgrade");
			ItemStack mon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("travelersbackpack:netherite")));
			balo.getMethod("initializeSize", ItemStack.class).invoke(null, mon);
			var tao = balo.getConstructor(ItemStack.class, moKieu, Player.class);
			Object kieu = moKieu.getField("EQUIPPED").get(null), o = tao.newInstance(mon, kieu, a), oNang = balo.getMethod("getUpgrades").invoke(o);
			oNang.getClass().getMethod("setStackInSlot", int.class, ItemStack.class).invoke(oNang, 0, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("travelersbackpack:magnet_upgrade"))));
			var tim = (java.util.Optional<?>) balo.getMethod("getUpgrade", Class.class).invoke(tao.newInstance(mon, kieu, a), nam);
			kiem("ba lo thu co nang cap nam cham", tim.isPresent(), mon);
			if (tim.isEmpty()) return;
			for (ItemEntity e : ds) {
				e.setPos(6.5, 300, 8.5);
				e.tickCount = 81; // ba lô chờ quá 80 nhịp mới đụng tới đồ chủ nó ném
			}
			var hut = nam.getMethod("teleportNearbyItems", Vec3.class, Level.class, Player.class);
			hut.invoke(tim.get(), a.position(), w, a);
			kiem("ba lo dang mang: khong dua ve do minh tu nem", tuNem.getX() == 6.5, tuNem.position());
			kiem("ba lo dang mang: van dua ve do khac", nguoiKhac.getX() == 4.5 && rot.getX() == 4.5, nguoiKhac.position() + " " + rot.position());
			hut.invoke(tim.get(), new Vec3(4.5, 299, 8.5), w, a);
			kiem("ba lo dat duoi dat: van hut do nem vao", tuNem.getX() == 4.5, tuNem.position());
		} finally {
			ds.forEach(ItemEntity::discard);
		}
	}

	/** Exposure hỏi tên công trình ở chỗ nằm ngoài khung mọi công trình: phải trả lời "không", không được ném lỗi (mất tấm ảnh). */
	private static void chupGanCongTrinh(MinecraftServer s) throws Exception {
		ServerLevel w = s.overworld();
		var hoi = Class.forName("io.github.mortuusars.exposure.world.level.LevelUtil").getDeclaredMethod("lambda$getStructuresAt$0", ServerLevel.class, BlockPos.class, Structure.class);
		hoi.setAccessible(true);
		Structure loai = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).iterator().next();
		Object thay;
		try {
			thay = hoi.invoke(null, w, new BlockPos(8, 300, 8), loai);
		} catch (java.lang.reflect.InvocationTargetException loi) {
			thay = loi.getCause();
		}
		kiem("Exposure: dung ngoai khung cong trinh thi khong loi", Boolean.FALSE.equals(thay), thay);
	}

	/** Chạy một nhịp phút và trả về các dòng "phut", "tre" mà nhịp đó ghi thêm vào sổ. */
	private static List<JsonObject> nhipPhut(MinecraftServer s) throws Exception {
		Path f = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri/sodo.jsonl");
		Dia.sau(SoDo::xa);
		ghiXong();
		int n = doc(f).size();
		DqChung.ghiPhut(s);
		Dia.sau(SoDo::xa);
		ghiXong();
		List<String> d = doc(f);
		return d.subList(n, d.size()).stream().map(x -> JsonParser.parseString(x).getAsJsonObject())
			.filter(o -> o.get("su").getAsString().equals("phut") || o.get("su").getAsString().equals("tre")).toList();
	}

	private static boolean coTre(JsonObject dong, ServerPlayer p) {
		JsonObject tre = dong.getAsJsonObject("tre");
		return tre != null && tre.has(p.getStringUUID()) && tre.get(p.getStringUUID()).getAsInt() >= 0;
	}

	/** Độ trễ mạng trong sổ đo. Người giả được thêm vào danh sách online ngay trong một tick rồi bỏ ra. */
	private static void doTre(MinecraftServer s) throws Exception {
		Nguoi choi = new Nguoi(s.overworld(), "ThuTreA"), treo = new Nguoi(s.overworld(), "ThuTreB");
		TreoMay.ep(choi.getUUID(), false);
		TreoMay.ep(treo.getUUID(), true);
		var ds = s.getPlayerList().getPlayers();
		try {
			List<JsonObject> d = nhipPhut(s);
			kiem("khong ai online: nhip phut khong ghi dong nao", ds.isEmpty() && d.isEmpty(), d);
			ds.add(treo);
			d = nhipPhut(s);
			kiem("chi co nguoi treo: mot dong tre rieng, khong phai phut", d.size() == 1 && d.getFirst().get("su").getAsString().equals("tre") && !d.getFirst().has("ai") && coTre(d.getFirst(), treo), d);
			ds.add(choi);
			d = nhipPhut(s);
			boolean mot = d.size() == 1 && d.getFirst().get("su").getAsString().equals("phut");
			kiem("dong phut co tre dung uuid, so khong am", mot && coTre(d.getFirst(), choi) && d.getFirst().getAsJsonObject("tre").size() == 2, d);
			String ai = mot ? d.getFirst().getAsJsonArray("ai").toString() : "";
			kiem("nguoi treo khong co trong ai nhung co trong tre", mot && ai.equals("[\"" + choi.getStringUUID() + "\"]") && coTre(d.getFirst(), treo), d);
		} finally {
			ds.remove(choi);
			ds.remove(treo);
			TreoMay.ep(choi.getUUID(), null);
			TreoMay.ep(treo.getUUID(), null);
		}
	}

	/** Đồng hồ thật của server: lúc này không ai online. */
	private static void dongHoThat(MinecraftServer s) {
		long[] m = new long[2];
		VIEC.add(() -> {
			kiem("khong ai online khi thu", s.getPlayerList().getPlayers().isEmpty(), s.getPlayerList().getPlayerCount());
			m[0] = gio(s);
			m[1] = s.overworld().getGameTime();
			return 200;
		});
		VIEC.add(() -> {
			kiem("de trong: dong ho lech 0 tick, gio game van chay", gio(s) == m[0] && s.overworld().getGameTime() - m[1] >= 200, "dong ho +" + (gio(s) - m[0]) + ", game +" + (s.overworld().getGameTime() - m[1]));
			kiem("goi gui client co toc do 0", DongHo.nghi() && !tocDo(s).isEmpty() && tocDo(s).stream().allMatch(r -> r == 0), tocDo(s));
			CongTac.dat("g7", false);
			m[0] = gio(s);
			return 100;
		});
		VIEC.add(() -> {
			long them = gio(s) - m[0];
			kiem("tat g7: dong ho chay lai, client duoc toc do 1", them >= 99 && !DongHo.nghi() && tocDo(s).stream().anyMatch(r -> r > 0), "+" + them + " " + tocDo(s));
			CongTac.dat("g7", true);
			return 2;
		});
		VIEC.add(() -> {
			m[0] = gio(s);
			return 100;
		});
		VIEC.add(() -> {
			kiem("bat lai g7: dung", gio(s) == m[0] && DongHo.nghi(), "+" + (gio(s) - m[0]));
			NHAT.clear();
			m[1] = Ngay.homNay(s);
			lenhMc(s, "time add 24000");
			return 3;
		});
		VIEC.add(() -> {
			kiem("sangNgay phat mot lan khi sang ngay", NHAT.equals(List.of("ngay:" + (m[1] + 1))) && gio(s) == m[0] + 24000, NHAT + " gio +" + (gio(s) - m[0]));
			lenhMc(s, "time add -24000"); // trả đồng hồ về chỗ cũ
			return 3;
		});
		VIEC.add(() -> {
			kiem("lui gio khong phat sangNgay", NHAT.size() == 1, NHAT);
			return 0;
		});
	}
}
