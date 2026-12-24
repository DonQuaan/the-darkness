package quantri;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import dqchung.LenhChoi;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;

/**
 * Tự kiểm /nha, Quay lại, Tới bạn, chỗ nối với mod raid, duan và vùng nhà mới. Chỉ có trên server thử: lệnh console quantri-tukiem-g4, kết quả ở log, dòng [TuKiem].
 * Kèm quantri-tukiem-g4 do (tick nặng nhất từ lần hỏi trước) và cot &lt;người&gt; (người đó thấy những cột dịch chuyển nào).
 */
final class TuKiemG4 {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	/** Bệ thử giữa trời, ngoài vùng Căn cứ. */
	private static final BlockPos A = new BlockPos(8, 200, 320);
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static int cho;
	private static BooleanSupplier doi;
	private static int conDoi;
	private static int dat;
	private static int hong;
	private static boolean tranThu;
	private static long dauTick;
	private static long nangNhat;

	interface Buoc {
		void chay() throws Exception;
	}

	/** Người giả bị đánh được và ghi lại tin được gửi cho mình. */
	private static final class Nguoi extends FakePlayer {
		final List<String> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
			dat(Vec3.atBottomCenterOf(A));
		}

		void dat(Vec3 v) {
			setPos(v.x, v.y, v.z);
			setDeltaMovement(Vec3.ZERO);
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
		}

		@Override
		public void sendSystemMessage(Component c) {
			tin.add(c.getString());
		}

		/** Tin mới nhất có chứa đoạn này không; hỏi xong xoá sổ. */
		boolean nghe(String doan) {
			boolean co = tin.stream().anyMatch(t -> t.contains(doan));
			tin.clear();
			return co;
		}
	}

	private TuKiemG4() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			nangNhat = Math.max(nangNhat, System.nanoTime() - dauTick);
			chayViec();
		});
	}

	private static void chayViec() {
		if (cho > 0) {
			cho--;
			return;
		}
		if (doi != null) {
			if (!doi.getAsBoolean() && --conDoi > 0) return;
			doi = null;
		}
		while (cho == 0 && doi == null && !VIEC.isEmpty()) {
			try {
				VIEC.poll().chay();
			} catch (Throwable e) {
				hong++;
				Bridge.LOG.error("[TuKiem] HONG: nem loi", e);
			}
		}
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("quantri-tukiem-g4").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [TuKiem]"), false);
				return 1;
			})
			.then(Commands.literal("do").executes(c -> {
				String t = String.format("tick nang nhat %.1f ms", nangNhat / 1e6);
				nangNhat = 0;
				c.getSource().sendSuccess(() -> Component.literal(t), false);
				return 1;
			}))
			.then(Commands.literal("cot").then(Commands.argument("ten", StringArgument.word()).executes(c -> {
				ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgument.getString(c, "ten"));
				if (p == null) return 0;
				try {
					String t = cot(p);
					c.getSource().sendSuccess(() -> Component.literal(t), false);
				} catch (ReflectiveOperationException e) {
					Bridge.LOG.error("[TuKiem] khong hoi duoc Waystones", e);
					return 0;
				}
				return 1;
			})))
			// đổi tên cột đúng theo đường của gói tin từ màn hình đặt tên
			.then(Commands.literal("datten").then(Commands.argument("ten", StringArgument.word()).then(Commands.argument("cotten", StringArgument.word()).executes(c -> {
				ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgument.getString(c, "ten"));
				if (p == null) return 0;
				try {
					String t = datTen(p, StringArgument.getString(c, "cotten"));
					c.getSource().sendSuccess(() -> Component.literal(t), false);
				} catch (ReflectiveOperationException e) {
					Bridge.LOG.error("[TuKiem] khong goi duoc Waystones", e);
					return 0;
				}
				return 1;
			})))));
	}

	// ---------- Waystones (không biên dịch chung nên gọi qua reflection) ----------
	private static final String WS = "net.blay09.mods.waystones.";

	private static Object goi(Object o, String ham) throws ReflectiveOperationException {
		return Class.forName(WS + "api.Waystone").getMethod(ham).invoke(o);
	}

	private static List<?> moiCot(MinecraftServer s) throws ReflectiveOperationException {
		Class<?> kho = Class.forName(WS + "store.SavedDataWaystonesStore");
		return (List<?>) kho.getMethod("getWaystones").invoke(kho.getMethod("get", MinecraftServer.class).invoke(null, s));
	}

	private static String cot(ServerPlayer p) throws ReflectiveOperationException {
		Collection<?> thay = (Collection<?>) Class.forName(WS + "core.PlayerWaystoneManager").getMethod("getTargetsForPlayer", ServerPlayer.class).invoke(null, p);
		var uid = new java.util.HashSet<Object>();
		for (Object w : thay) uid.add(goi(w, "getWaystoneUid"));
		var mayEdit = Class.forName(WS + "core.WaystonePermissionManager").getMethod("mayEditWaystone", ServerPlayer.class, Class.forName(WS + "api.Waystone"));
		StringBuilder b = new StringBuilder("op=" + !LenhNguoiChoi.biHan(p) + " thay=" + thay.size());
		for (Object w : moiCot(p.level().getServer())) {
			b.append(" | ").append(((BlockPos) goi(w, "getPos")).toShortString()).append(" ten=").append(((Component) goi(w, "getName")).getString())
				.append(" sinhSan=").append(goi(w, "wasGenerated")).append(" daCham=").append(goi(w, "wasSeen")).append(' ').append(goi(w, "getVisibility"))
				.append(" trongDanhSach=").append(uid.contains(goi(w, "getWaystoneUid"))).append(" suaDuoc=").append(((java.util.Optional<?>) mayEdit.invoke(null, p, w)).isEmpty());
		}
		return b.toString();
	}

	/** Đặt tên cột do chính người này đặt. */
	private static String datTen(ServerPlayer p, String ten) throws ReflectiveOperationException {
		Class<?> goi = Class.forName(WS + "network.message.ServerboundEditWaystonePacket");
		Class<?> xem = Class.forName(WS + "api.WaystoneVisibility");
		for (Object w : moiCot(p.level().getServer())) {
			if (!((java.util.Optional<?>) goi(w, "getOwnerUid")).equals(java.util.Optional.of(p.getUUID()))) continue;
			Object g = goi.getConstructor(UUID.class, String.class, xem).newInstance(goi(w, "getWaystoneUid"), ten, goi(w, "getVisibility"));
			goi.getMethod("handle", ServerPlayer.class, goi).invoke(null, p, g);
			return "ten moi=" + ((Component) goi(w, "getName")).getString();
		}
		return "khong thay cot cua nguoi nay";
	}

	// ---------- Phép thử ----------
	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void go(Nguoi p, String lenh) {
		p.tin.clear();
		LenhNguoiChoi.xuLy(p, lenh);
	}

	private static void sau(int tick) {
		cho = tick;
	}

	/** Đợi tới lúc chuyến đi của người này xong, tối đa 40 giây (lần đầu phải sinh chunk Căn cứ). */
	private static void doiDi(Nguoi p) {
		doi = () -> !DiChuyen.dangDi(p.getUUID());
		conDoi = 800;
	}

	private static boolean oCanCu(Nguoi p) {
		BlockPos b = p.blockPosition();
		return VungBaoVe.cacVung("minecraft:overworld").stream().limit(1).anyMatch(v -> Math.abs(b.getX() - (v[0] + v[2]) / 2) <= 2 && Math.abs(b.getZ() - (v[1] + v[3]) / 2) <= 2);
	}

	private static boolean gan(Nguoi p, BlockPos o, double xa) {
		return p.position().distanceTo(Vec3.atBottomCenterOf(o)) <= xa;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi p = new Nguoi(w, "KiemNha");
		BlockPos giuong = A.offset(4, 0, 0), neo = A.offset(-4, 0, 0), dungNham = A.offset(0, 0, 8);
		Vec3 dau = Vec3.atBottomCenterOf(A);
		DiChuyen.dangKyTran((level, pos) -> tranThu && pos.closerThan(A, 16));

		VIEC.add(() -> {
			w.setChunkForced(A.getX() >> 4, A.getZ() >> 4, true);
			for (int x = -6; x <= 6; x++) for (int z = -3; z <= 10; z++) {
				w.setBlock(A.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
				for (int y = 0; y < 3; y++) w.setBlock(A.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
			}
			sau(20);
		});
		// ---- bộ lọc lệnh
		VIEC.add(() -> {
			kiem("nguoi thu khong phai op", LenhNguoiChoi.biHan(p), "");
			go(p, "gamemode creative");
			kiem("lenh la bi chan, cau nhac co /nha", p.tin.stream().anyMatch(t -> t.contains("/tp") && t.contains("/nha")), p.tin);
			var goiY = LenhNguoiChoi.goiY(p, "/n").getList().stream().map(x -> x.getText()).toList();
			kiem("goi y ten lenh, khong co dq", goiY.contains("nha") && LenhNguoiChoi.goiY(p, "/d").isEmpty() && LenhNguoiChoi.goiY(p, "/t").getList().stream().anyMatch(x -> x.getText().equals("tp")), goiY);
			kiem("cac lenh co trong LenhChoi", LenhChoi.co("nha") && LenhChoi.co("dq quaylai") && LenhChoi.co("dq toi"), "");
			go(p, "dq quaylai");
			kiem("chua di dau thi khong quay lai duoc", !DiChuyen.dangDi(p.getUUID()) && p.nghe("Chưa có chỗ"), p.position());
		});
		// ---- chưa có giường: về Căn cứ
		VIEC.add(() -> {
			go(p, "nha");
			kiem("/nha cua nguoi thuong duoc nhan, dang dem", DiChuyen.dangDi(p.getUUID()), "");
			sau(30);
		});
		VIEC.add(() -> {
			kiem("sau 1,5 giay van chua di", DiChuyen.dangDi(p.getUUID()) && p.position().equals(dau), p.position());
			doiDi(p);
		});
		VIEC.add(() -> kiem("khong co giuong: ve tam Can cu", oCanCu(p) && w.noCollision(p, p.getBoundingBox().deflate(1e-6)) && p.tin.stream().anyMatch(t -> t.contains("Đã về Căn cứ")), p.position() + " " + p.tin));
		VIEC.add(() -> {
			go(p, "dq quaylai");
			doiDi(p);
		});
		VIEC.add(() -> {
			kiem("quay lai dung cho vua roi", gan(p, A, 1.5), p.position());
			go(p, "dq quaylai");
			kiem("chi quay lai duoc mot lan", !DiChuyen.dangDi(p.getUUID()) && p.nghe("Chưa có chỗ"), "");
		});
		// ---- huỷ khi nhúc nhích hoặc bị đánh
		VIEC.add(() -> {
			p.dat(dau);
			go(p, "nha");
			sau(20);
		});
		VIEC.add(() -> {
			p.dat(dau.add(0.05, 0, 0));
			sau(3);
		});
		VIEC.add(() -> {
			kiem("lech 0,05 khoi van dem tiep", DiChuyen.dangDi(p.getUUID()), "");
			p.dat(dau.add(0.3, 0, 0));
			sau(3);
		});
		VIEC.add(() -> {
			kiem("nhuc nhich 0,3 khoi thi huy", !DiChuyen.dangDi(p.getUUID()) && p.nghe("nhúc nhích"), p.position());
			sau(80);
		});
		VIEC.add(() -> {
			kiem("huy roi thi khong di dau ca", gan(p, A, 1), p.position());
			p.dat(dau);
			go(p, "nha");
			sau(10);
		});
		VIEC.add(() -> {
			p.setHealth(p.getMaxHealth());
			boolean trung = p.hurtServer(w, w.damageSources().generic(), 2);
			kiem("bi danh thi huy", trung && !DiChuyen.dangDi(p.getUUID()) && p.nghe("bị đánh"), "trung=" + trung + " mau=" + p.getHealth());
			p.setHealth(p.getMaxHealth());
		});
		// ---- giường
		VIEC.add(() -> {
			var bed = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
			w.setBlock(giuong.south(), bed.setValue(BedBlock.PART, BedPart.FOOT), 18);
			w.setBlock(giuong, bed.setValue(BedBlock.PART, BedPart.HEAD), 18);
			p.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(w.dimension(), giuong, 0, 0), false), false);
			p.dat(dau);
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			kiem("ve canh giuong", gan(p, giuong, 2.5) && w.noCollision(p, p.getBoundingBox().deflate(1e-6)) && p.nghe("Đã về nhà"), p.position());
			// đang ngủ: người giả không tự nằm được nên đặt thẳng chỗ ngủ
			p.setSleepingPos(giuong);
			p.dat(Vec3.atBottomCenterOf(giuong).add(0, 0.6, 0));
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			kiem("dang ngu van ve duoc, day khoi giuong", !p.isSleeping() && p.nghe("Đã về nhà"), p.position());
			w.setBlock(giuong.south(), Blocks.AIR.defaultBlockState(), 18);
			w.setBlock(giuong, Blocks.AIR.defaultBlockState(), 18);
			p.dat(dau);
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> kiem("giuong da mat: bao mot dong roi ve Can cu", oCanCu(p) && p.tin.stream().anyMatch(t -> t.contains("Không thấy giường")), p.tin));
		// ---- neo hồi sinh: tới cạnh, không tiêu nấc nào
		VIEC.add(() -> {
			w.setBlock(neo, Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE, 1), 18);
			p.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(w.dimension(), neo, 0, 0), false), false);
			p.dat(dau);
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			var st = w.getBlockState(neo);
			kiem("ve canh neo hoi sinh, khong ton nac", gan(p, neo, 2.5) && st.is(Blocks.RESPAWN_ANCHOR) && st.getValue(RespawnAnchorBlock.CHARGE) == 1, p.position());
			w.setBlock(neo, Blocks.AIR.defaultBlockState(), 18);
			p.setRespawnPosition(null, false);
		});
		// ---- Quay lại: trận, hạn, chỗ nguy hiểm
		VIEC.add(() -> {
			DiChuyen.QUAY_LAI.put(p.getUUID(), diem(w, dau, 0));
			p.dat(dau.add(3, 0, 3));
			tranThu = true;
			go(p, "dq quaylai");
			kiem("dang co tran thi tu choi", !DiChuyen.dangDi(p.getUUID()) && p.nghe("trận đánh") && DiChuyen.QUAY_LAI.containsKey(p.getUUID()), "");
			tranThu = false;
			DiChuyen.QUAY_LAI.put(p.getUUID(), diem(w, dau, 16 * 60_000));
			go(p, "dq quaylai");
			kiem("qua 15 phut thi het", !DiChuyen.dangDi(p.getUUID()) && p.nghe("Chưa có chỗ"), "");
			w.setBlock(dungNham, Blocks.LAVA.defaultBlockState(), 18);
			DiChuyen.QUAY_LAI.put(p.getUUID(), diem(w, Vec3.atBottomCenterOf(dungNham), 0));
			go(p, "dq quaylai");
			doiDi(p);
		});
		VIEC.add(() -> {
			boolean keDungNham = w.getBlockStates(p.getBoundingBox().inflate(0.7, 0, 0.7).expandTowards(0, -2, 0)).anyMatch(x -> x.is(Blocks.LAVA));
			kiem("cho chet trong dung nham: khong dua vao hay ke dung nham", !keDungNham, p.position() + " " + p.tin);
			w.setBlock(dungNham, Blocks.AIR.defaultBlockState(), 18);
			p.dat(dau);
			DiChuyen.QUAY_LAI.put(p.getUUID(), diem(w, new Vec3(A.getX() + 0.5, w.getMinY() - 20, A.getZ() + 0.5), 0));
			go(p, "dq quaylai");
			doiDi(p);
		});
		VIEC.add(() -> kiem("cho duoi day vuc: tu choi", gan(p, A, 1) && p.nghe("nguy hiểm"), p.position()));
		// ---- chết
		VIEC.add(() -> {
			Nguoi chet = new Nguoi(w, "KiemChet");
			chet.dat(dau.add(2, 0, 2));
			DiChuyen.QUAY_LAI.remove(chet.getUUID());
			chet.kill(w);
			var d = DiChuyen.QUAY_LAI.get(chet.getUUID());
			kiem("chet thi ghi cho chet", d != null && d.cho().distanceTo(dau.add(2, 0, 2)) < 1, d);
		});
		// ---- Tới bạn, và hai cửa cho mod khác
		VIEC.add(() -> {
			Nguoi q = new Nguoi(w, "KiemBan");
			q.dat(dau.add(3, 0, 3));
			var cu = LenhNguoiChoi.dsNguoi;
			LenhNguoiChoi.dsNguoi = x -> List.of(p, q);
			try {
				p.dat(dau);
				go(p, "dq toi KiemBan");
				kiem("dq toi: toi cho ban", p.position().distanceTo(q.position()) < 0.1, p.position());
			} finally {
				LenhNguoiChoi.dsNguoi = cu;
			}
			Object hoi = FabricLoader.getInstance().getObjectShare().get("dqquantri:coQuayLai");
			@SuppressWarnings("unchecked")
			Predicate<ServerPlayer> f = (Predicate<ServerPlayer>) hoi;
			DiChuyen.QUAY_LAI.remove(p.getUUID());
			boolean khong = !f.test(p);
			DiChuyen.ghiDiem(p);
			kiem("coQuayLai cho man hinh phim G", khong && f.test(p), "");
			boolean coRaid = false;
			try {
				Class.forName("dqraid.RaidApi").getMethod("ngheTruocKhiToiCanCu", java.util.function.Consumer.class);
				coRaid = true;
			} catch (ReflectiveOperationException e) {
				Bridge.LOG.info("[TuKiem] khong co mod raid ban moi, bo qua phan noi");
			}
			if (coRaid) kiem("da noi voi mod raid va khong co tran thi cho quay lai", LenhChoi.co("dq cancu") && !DiChuyen.dangCoTran(w, A), "");
		});
		// ---- Tới căn cứ của mod raid rồi Quay lại
		VIEC.add(() -> {
			p.dat(dau);
			DiChuyen.QUAY_LAI.remove(p.getUUID());
			Object duoc = false;
			try {
				duoc = Class.forName("dqraid.RaidApi").getMethod("toiCanCu", ServerPlayer.class).invoke(null, p);
			} catch (ReflectiveOperationException e) {
				Bridge.LOG.info("[TuKiem] khong co mod raid ban moi");
			}
			if (!Boolean.TRUE.equals(duoc)) {
				Bridge.LOG.info("[TuKiem] BO QUA: raid khong cho toi can cu luc nay ({})", p.tin);
				return;
			}
			doi = () -> p.position().distanceTo(dau) > 10;
			conDoi = 800;
			VIEC.addFirst(() -> {
				kiem("Quay lai sau khi mod raid dua ve can cu", DiChuyen.quayLaiDuoc(p), p.position());
				go(p, "dq quaylai");
				doiDi(p);
				VIEC.addFirst(() -> kiem("ve dung cho truoc khi toi can cu", gan(p, A, 1.5), p.position()));
			});
		});
		// ---- công tắc
		VIEC.add(() -> {
			p.dat(dau);
			CongTac.dat("g4.nha", false);
			go(p, "nha");
			boolean tat1 = !DiChuyen.dangDi(p.getUUID()) && p.nghe("tạm tắt");
			CongTac.dat("g4.nha", true);
			CongTac.dat("g4.quaylai", false);
			go(p, "dq quaylai");
			boolean tat2 = !DiChuyen.dangDi(p.getUUID()) && p.nghe("tạm tắt");
			CongTac.dat("g4.quaylai", true);
			kiem("cong tac g4.nha, g4.quaylai", tat1 && tat2, tat1 + " " + tat2);
		});
		// ---- vùng nhà mới
		VIEC.add(() -> {
			Path f = Files.createTempDirectory("vungnha").resolve("vungnha.json");
			BlockPos o = A.offset(0, 0, 3), o2 = A.offset(200, 0, 0);
			VungBaoVe.docNha(f);
			VungBaoVe.gop();
			boolean truoc = VungBaoVe.gan(w, o, 0);
			Files.writeString(f, vungJson(o));
			VungBaoVe.docNha(f);
			VungBaoVe.gop();
			kiem("doc vungnha.json: vung moi duoc bao ve, Can cu giu nguyen", !truoc && VungBaoVe.gan(w, o, 0) && VungBaoVe.gan(w, new BlockPos(8, 100, 8), 0), "");
			Files.writeString(f, "{ hong");
			VungBaoVe.docNha(f);
			VungBaoVe.gop();
			kiem("tep hong thi giu ban cu", VungBaoVe.gan(w, o, 0), "");
			CongTac.dat("g2", false);
			VungBaoVe.gop();
			boolean tat = !VungBaoVe.gan(w, o, 0);
			CongTac.dat("g2", true);
			VungBaoVe.gop();
			kiem("tat g2 thi bo vung nha, bat lai thi co", tat && VungBaoVe.gan(w, o, 0), "");
			Files.writeString(f, vungJson(o2) + " ");
			VungBaoVe.docNha(f);
			VungBaoVe.gop();
			kiem("tep doi thi doc lai", VungBaoVe.gan(w, o2, 0) && !VungBaoVe.gan(w, o, 0), "");
			Files.delete(f);
			VungBaoVe.docNha(f);
			VungBaoVe.gop();
			kiem("xoa tep thi het vung nha", !VungBaoVe.gan(w, o2, 0), "");
			kiem("co cua cho mod duan bao doc lai", FabricLoader.getInstance().getObjectShare().get("dqquantri:docVungNha") instanceof Runnable, "");
			VungBaoVe.docNha(VungBaoVe.tepNha(s));
		});
		VIEC.add(() -> {
			for (int x = -6; x <= 6; x++) for (int z = -3; z <= 10; z++) w.setBlock(A.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
			w.setChunkForced(A.getX() >> 4, A.getZ() >> 4, false);
			DiChuyen.QUAY_LAI.clear();
			Bridge.LOG.info("[TuKiem] XONG G4: {} dat, {} HONG", dat, hong);
		});
	}

	private static DiChuyen.Diem diem(ServerLevel w, Vec3 v, long cuMs) {
		return new DiChuyen.Diem(w.dimension(), v, 0, 0, System.currentTimeMillis() - cuMs);
	}

	private static String vungJson(BlockPos o) {
		return "{\"vung\":[{\"chieu\":\"minecraft:overworld\",\"tu\":[" + (o.getX() - 2) + "," + (o.getY() - 2) + "," + (o.getZ() - 2) + "],\"den\":["
			+ (o.getX() + 2) + "," + (o.getY() + 2) + "," + (o.getZ() + 2) + "]}]}";
	}
}
