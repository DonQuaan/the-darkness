package quantri;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqcanbang.NapTruoc;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.LenhChoi;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.Mth;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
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
	private static final BlockPos NHA = A.offset(-3, 0, 2);
	private static final String CAN_CU = "\"tu\":[-166,-64,-102],\"den\":[173,319,91]";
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
		return gan(p, NHA, 1);
	}

	/** Tệp vùng bảo vệ thử: Căn cứ thật, thêm "nha" trên bệ đá (máy thử có thể không có đất ở chỗ thật). */
	private static void docThu(String vung, @Nullable BlockPos nha) throws Exception {
		Path f = Files.createTempDirectory("vungthu").resolve("quantri-vungbaove.json");
		Files.writeString(f, "{\"vung\":[{\"chieu\":\"minecraft:overworld\"," + vung + "}]"
			+ (nha == null ? "" : ",\"nha\":{\"cho\":[" + (nha.getX() + 0.5) + "," + nha.getY() + "," + (nha.getZ() + 0.5) + "],\"yaw\":180}") + "}");
		VungBaoVe.doc(f);
	}

	private static double ngang(Entity a, Entity b) {
		return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
	}

	/** Đang quay mặt về phía kia (lệch dưới 2 độ). */
	private static boolean nhin(Entity ai, Entity kia) {
		float yaw = (float) Math.toDegrees(Math.atan2(ai.getX() - kia.getX(), kia.getZ() - ai.getZ()));
		return Math.abs(Mth.wrapDegrees(ai.getYRot() - yaw)) < 2;
	}

	private static boolean gan(Nguoi p, BlockPos o, double xa) {
		return p.position().distanceTo(Vec3.atBottomCenterOf(o)) <= xa;
	}

	/** Số chunk đang có mặt trong ô 7x7 quanh chỗ này. */
	private static int coMat(ServerLevel w, BlockPos o) {
		ChunkPos c = ChunkPos.containing(o);
		int n = 0, r = NapTruoc.BAN_KINH;
		for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (w.getChunkSource().getChunkNow(c.x() + x, c.z() + z) != null) n++;
		return n;
	}

	/**
	 * /nha về một chỗ xa: trong lúc đếm, ô 7x7 có mặt khi bật g4.naptruoc, chỉ 3x3 khi tắt. Đất được sinh sẵn rồi cất đi trước,
	 * để trong 3 giây đếm chỉ còn việc đọc lại từ đĩa.
	 */
	private static void henNapTruoc(ServerLevel w, Nguoi p, Vec3 dau, BlockPos xa, boolean bat) {
		VIEC.add(() -> {
			docThu(CAN_CU, xa);
			doi = () -> {
				w.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SPAWN, ChunkPos.containing(xa), NapTruoc.BAN_KINH);
				return coMat(w, xa) == 49;
			};
			conDoi = 1200;
		});
		VIEC.add(() -> {
			doi = () -> coMat(w, xa) == 0;
			conDoi = 600;
		});
		VIEC.add(() -> {
			kiem("cho ve nha da cat truoc khi thu", coMat(w, xa) == 0, coMat(w, xa));
			CongTac.dat("g4.naptruoc", bat);
			p.dat(dau);
			go(p, "nha");
			if (bat) {
				doi = () -> coMat(w, xa) == 49 || !DiChuyen.dangDi(p.getUUID());
				conDoi = 55;
			} else sau(50);
		});
		VIEC.add(() -> {
			int n = coMat(w, xa);
			kiem(bat ? "/nha dang dem: o 7x7 quanh nha da co mat" : "/nha tat g4.naptruoc: chi 3x3 nhu cu", DiChuyen.dangDi(p.getUUID()) && n == (bat ? 49 : 9), n + " chunk, dang di " + DiChuyen.dangDi(p.getUUID()));
			CongTac.dat("g4.naptruoc", true);
			p.dat(dau.add(0.3, 0, 0)); // nhúc nhích để huỷ
			sau(3);
		});
		VIEC.add(() -> {
			docThu(CAN_CU, NHA);
			p.dat(dau);
		});
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi p = new Nguoi(w, "KiemNha");
		BlockPos giuong = A.offset(4, 0, 0), neo = A.offset(-4, 0, 0), dungNham = A.offset(0, 0, 8);
		Vec3 dau = Vec3.atBottomCenterOf(A);
		DiChuyen.dangKyTran((level, pos) -> tranThu && pos.closerThan(A, 16));

		VIEC.add(() -> {
			VungBaoVe.doc();
			var that = VungBaoVe.choNha();
			kiem("tep cau hinh that co cho /nha", that != null && that.cho().equals(new Vec3(-10.5, 70, -3.5)) && that.yaw() == 180, that);
			docThu(CAN_CU, NHA);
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
			// /skin: chỉ ba dạng cho chính mình, tên lạ và địa chỉ web không lọt xuống SkinRestorer
			var gocSkin = Skin.chay;
			List<String> daChay = new java.util.ArrayList<>();
			try {
				Skin.chay = (ng, l) -> daChay.add(l);
				for (String l : new String[] {"skin", "skin web classic http://a.b/c.png", "skin set web slim http://a.b/c.png", "skin Notch Alex", "skin set mojang Notch @a", "skin reset @a", "skin clear KiemB", "skin a\"b", "skin set", "skin ely", "skin config reload", "skin refresh"}) go(p, l);
				kiem("/skin: dang la, dia chi web, nguoi khac deu bi chan", daChay.isEmpty() && p.nghe("/skin <tên Minecraft>"), daChay);
				go(p, "skin Notch");
				kiem("/skin <ten>: bao dang tai", p.nghe("Đang tải skin"), "");
				go(p, "skin Alex_1");
				kiem("/skin <ten>: chay dung lenh, doi lien thi phai nghi", daChay.equals(List.of("skin set mojang Notch")) && p.nghe("giây nữa"), daChay);
				Skin.xoaNghi(p.getUUID());
				go(p, "skin ely Alex_1");
				Skin.xoaNghi(p.getUUID());
				go(p, "skin bo");
				kiem("/skin ely, /skin bo", daChay.equals(List.of("skin set mojang Notch", "skin set ely.by Alex_1", "skin reset")), daChay);
				CongTac.dat("skin", false);
				Skin.xoaNghi(p.getUUID());
				go(p, "skin Notch");
				kiem("/skin: cong tac tat thi khong chay", daChay.size() == 3 && p.nghe("tạm tắt"), daChay);
			} finally {
				CongTac.dat("skin", true);
				Skin.chay = gocSkin;
				Skin.xoaNghi(p.getUUID());
			}
			// CleanChat giấu trả lời của lệnh gốc: người chơi phải nghe được lời của server, kể cả khi hỏng
			go(p, "skin bo");
			Skin.xoaNghi(p.getUUID());
			kiem("/skin bo that: nghe duoc cau tra loi cua SkinRestorer", p.nghe("không mang skin nào"), p.tin);
			java.util.function.BiFunction<String, Boolean, String> noi = (k, bo) -> {
				var l = Skin.traLoi(net.minecraft.network.chat.Component.empty().append(net.minecraft.network.chat.Component.translatable("skinrestorer.command.skin." + k, "x")), bo);
				return l == null ? "" : l.chu();
			};
			kiem("/skin: du cau cho doi duoc, hong, bo xong; cau la thi im", noi.apply("ok", false).startsWith("Đã đổi skin") && noi.apply("failed", false).startsWith("Không lấy được")
				&& noi.apply("no_changes", false).contains("đúng skin này") && noi.apply("ok", true).contains("vào lại") && noi.apply("config_reloaded", false).isEmpty(), "");
			kiem("/skin: goi y va SkinRestorer nhan dung lenh", LenhNguoiChoi.goiY(p, "/skin ").getList().stream().map(x -> x.getText()).toList().equals(List.of("bo", "ely")) && LenhNguoiChoi.goiY(p, "/skin ely ").isEmpty()
				&& java.util.stream.Stream.of("skin set mojang Notch", "skin set ely.by Alex_1", "skin reset", "skin clear").allMatch(l -> {
					try { // nút thứ hai mang đúng tên nghĩa là vào nhánh của SkinRestorer, không phải nhánh chữ tự do của LenhChoi
						var nut = p.level().getServer().getCommands().parseBox().parse(l, net.minecraft.commands.ParseContext.of(p.createCommandSourceStack())).unpack().getTopContext().getNodes();
						return nut.size() == l.split(" ").length && nut.get(1).getNode().getName().equals(l.split(" ")[1]);
					} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
						return false;
					}
				}), "");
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
			kiem("nhuc nhich 0,3 khoi thi huy", !DiChuyen.dangDi(p.getUUID()) && p.nghe("xê dịch"), p.position());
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
		// ---- /nha: nạp trước chỗ về
		henNapTruoc(w, p, dau, A.offset(5000, -130, 0), true);
		henNapTruoc(w, p, dau, A.offset(-5000, -130, 0), false);
		// ---- /nha: chỗ ghi trong cấu hình, chỗ bị xây lấp, tệp không ghi
		VIEC.add(() -> {
			p.dat(dau);
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			kiem("/nha dung dung cho trong cau hinh, quay yaw 180", p.position().distanceTo(Vec3.atBottomCenterOf(NHA)) < 0.1 && Math.abs(Mth.wrapDegrees(p.getYRot() - 180)) < 1, p.position() + " " + p.getYRot());
			for (int y = 0; y < 8; y++) w.setBlock(NHA.above(y), Blocks.STONE.defaultBlockState(), 2);
			p.dat(dau);
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			kiem("cho /nha bi xay thap de len: dung ben canh, cung mat dat, khong len noc", gan(p, NHA, 1.5) && p.getY() == A.getY() && w.noCollision(p, p.getBoundingBox().deflate(1e-6)), p.position());
			for (int y = 0; y < 8; y++) w.setBlock(NHA.above(y), Blocks.AIR.defaultBlockState(), 2);
			BlockPos tam = A.offset(0, 0, 6);
			docThu("\"tu\":[" + (tam.getX() - 2) + "," + (A.getY() - 2) + "," + (tam.getZ() - 2) + "],\"den\":[" + (tam.getX() + 2) + "," + (A.getY() + 2) + "," + (tam.getZ() + 2) + "]", null);
			p.dat(dau);
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			kiem("tep khong ghi \"nha\": van ve tam vung nhu cu", gan(p, A.offset(0, 0, 6), 1.5), p.position());
			docThu(CAN_CU, NHA);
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
			chet.hurtServer(w, w.damageSources().fellOutOfWorld(), 1000); // kill() giờ chỉ làm gục
			var d = DiChuyen.QUAY_LAI.get(chet.getUUID());
			kiem("chet thi ghi cho chet", d != null && d.chet() && d.cho().distanceTo(dau.add(2, 0, 2)) < 1, d);
		});
		// ---- Tới bạn, và hai cửa cho mod khác
		VIEC.add(() -> {
			Nguoi q = new Nguoi(w, "KiemBan");
			BlockPos choBan = A.offset(3, 0, 3);
			q.dat(Vec3.atBottomCenterOf(choBan));
			q.setYRot(0); // mặt hướng +z, sau lưng là -z (thực thể mới quay hướng ngẫu nhiên)
			var cu = LenhNguoiChoi.dsNguoi;
			LenhNguoiChoi.dsNguoi = x -> List.of(p, q);
			try {
				p.dat(dau);
				DiChuyen.QUAY_LAI.remove(p.getUUID());
				go(p, "dq toi KiemBan");
				kiem("dq toi: dung sau lung ban 1-2 khoi, cung san", ngang(p, q) >= 1 && ngang(p, q) <= 2 && p.getY() == q.getY() && p.getZ() < q.getZ() - 0.9, p.position());
				kiem("dq toi: quay mat ve phia ban", nhin(p, q), p.getYRot());
				var d = DiChuyen.QUAY_LAI.get(p.getUUID());
				kiem("toi ban thi ghi cho vua roi cho Quay lai", d != null && d.cho().distanceTo(dau) < 0.1 && DiChuyen.quayLaiDuoc(p), d);
				p.dat(dau);
				DiChuyen.QUAY_LAI.remove(p.getUUID());
				go(p, "tp KiemBan");
				d = DiChuyen.QUAY_LAI.get(p.getUUID());
				kiem("/tp cung ghi cho vua roi", d != null && d.cho().distanceTo(dau) < 0.1, d);
				for (int y = 0; y < 2; y++) w.setBlock(choBan.offset(0, y, -1), Blocks.STONE.defaultBlockState(), 2);
				p.dat(dau);
				go(p, "tp KiemBan");
				kiem("sau lung bi tuong: dung ben canh, khong xuyen tuong", Math.abs(p.getZ() - q.getZ()) < 0.5 && ngang(p, q) >= 1 && ngang(p, q) <= 2, p.position());
				for (int y = 0; y < 2; y++) w.setBlock(choBan.offset(0, y, -1), Blocks.AIR.defaultBlockState(), 2);
				BlockPos cot = A.offset(0, 6, 0);
				w.setBlock(cot.below(), Blocks.STONE.defaultBlockState(), 2);
				q.dat(Vec3.atBottomCenterOf(cot));
				p.dat(dau);
				go(p, "tp KiemBan");
				kiem("ban dung tren cot mot khoi: khong co san quanh thi dung trung", p.position().distanceTo(q.position()) < 0.1, p.position());
				w.setBlock(cot.below(), Blocks.AIR.defaultBlockState(), 2);
				w.setBlock(choBan, Blocks.LAVA.defaultBlockState(), 18);
				q.dat(Vec3.atBottomCenterOf(choBan));
				p.dat(dau);
				DiChuyen.QUAY_LAI.remove(p.getUUID());
				go(p, "tp KiemBan");
				kiem("ban dang trong dung nham: tu choi co cau ro, khong ghi diem", p.position().equals(dau) && p.nghe("dung nham") && !DiChuyen.QUAY_LAI.containsKey(p.getUUID()), p.position() + " " + p.tin);
				w.setBlock(choBan, Blocks.FIRE.defaultBlockState(), 18);
				go(p, "dq toi KiemBan");
				kiem("ban dang dung trong lua: tu choi", p.position().equals(dau) && p.nghe("lửa"), p.position());
				w.setBlock(choBan, Blocks.AIR.defaultBlockState(), 18);
				// bạn đang bay cao 150 khối: xuống sàn ngay bên dưới, không ở giữa trời
				Vec3 caoBan = Vec3.atBottomCenterOf(choBan).add(0, 150, 0);
				q.dat(caoBan);
				p.dat(dau);
				go(p, "tp KiemBan");
				kiem("ban bay cao 150 khoi: dung tren san ngay ben duoi", p.getY() == A.getY() && ngang(p, q) < 0.1 && p.nghe("trên cao"), p.position() + " " + p.tin);
				w.setBlock(choBan.below(), Blocks.LAVA.defaultBlockState(), 18);
				p.dat(dau);
				DiChuyen.QUAY_LAI.remove(p.getUUID());
				go(p, "tp KiemBan");
				kiem("ban bay cao tren dung nham: tu choi", p.position().equals(dau) && p.nghe("dung nham") && !DiChuyen.QUAY_LAI.containsKey(p.getUUID()), p.position() + " " + p.tin);
				w.setBlock(choBan.below(), Blocks.STONE.defaultBlockState(), 2);
				p.getAbilities().mayfly = true;
				go(p, "tp KiemBan");
				kiem("nguoi toi bay duoc: toi dung cho ban tren cao", p.position().distanceTo(caoBan) < 0.1, p.position());
				p.getAbilities().mayfly = false;
				// vừa chết rồi tới bạn: điểm Quay lại vẫn là chỗ chết
				q.dat(Vec3.atBottomCenterOf(choBan));
				Vec3 choNga = dau.add(-2, 0, 2);
				p.dat(choNga);
				DiChuyen.khiChet(p);
				p.dat(dau);
				go(p, "tp KiemBan");
				boolean bao = p.nghe("chỗ vừa chết");
				var dc = DiChuyen.QUAY_LAI.get(p.getUUID());
				kiem("toi ban khong ghi de cho chet", bao && dc != null && dc.chet() && dc.cho().distanceTo(choNga) < 0.1, dc);
				DiChuyen.QUAY_LAI.put(p.getUUID(), new DiChuyen.Diem(w.dimension(), choNga, 0, 0, System.currentTimeMillis() - 16 * 60_000, true));
				p.dat(dau);
				go(p, "tp KiemBan");
				dc = DiChuyen.QUAY_LAI.get(p.getUUID());
				kiem("cho chet het han thi ghi cho vua roi", dc != null && !dc.chet() && dc.cho().distanceTo(dau) < 0.1, dc);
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
		// ---- đang giữ chỗ chết còn hạn: /nha và Tới căn cứ không được ghi đè
		VIEC.add(() -> {
			p.dat(dau.add(-2, 0, 2));
			DiChuyen.khiChet(p);
			p.dat(dau);
			p.tin.clear();
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			var d = DiChuyen.QUAY_LAI.get(p.getUUID());
			boolean ve = p.tin.stream().anyMatch(t -> t.contains("Đã về Căn cứ"));
			kiem("/nha khong ghi de cho chet", ve && p.nghe("chỗ vừa chết") && d != null && d.chet() && d.cho().distanceTo(dau.add(-2, 0, 2)) < 0.1, d);
		});
		VIEC.add(() -> {
			// gọi đúng các hàm mod raid gọi trước khi đưa đi: chuông không sáng thì toiCanCu từ chối nên không đi đường đó được
			List<?> moc;
			try {
				var f = Class.forName("dqraid.Chuong").getDeclaredField("truocKhiToi");
				f.setAccessible(true);
				moc = (List<?>) f.get(null);
			} catch (ReflectiveOperationException e) {
				Bridge.LOG.info("[TuKiem] khong co mod raid ban moi, bo qua moc toi can cu");
				return;
			}
			@SuppressWarnings("unchecked")
			var ham = (List<java.util.function.Consumer<ServerPlayer>>) moc;
			p.dat(dau.add(-2, 0, 2));
			DiChuyen.khiChet(p);
			p.dat(dau);
			p.tin.clear();
			ham.forEach(f -> f.accept(p));
			var d = DiChuyen.QUAY_LAI.get(p.getUUID());
			kiem("toi can cu khong ghi de cho chet", p.nghe("chỗ vừa chết") && d != null && d.chet() && d.cho().distanceTo(dau.add(-2, 0, 2)) < 0.1, d);
			DiChuyen.QUAY_LAI.remove(p.getUUID());
			ham.forEach(f -> f.accept(p));
			d = DiChuyen.QUAY_LAI.get(p.getUUID());
			kiem("khong giu cho chet: toi can cu ghi cho vua roi", d != null && !d.chet() && d.cho().distanceTo(dau) < 0.1 && !p.nghe("chỗ vừa chết"), d);
		});
		// ---- chỗ chết không về được nữa thì thôi giữ: /nha phải ghi được chỗ vừa rời
		VIEC.add(() -> {
			var ham = net.minecraft.resources.ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.Identifier.fromNamespaceAndPath("mcendgame", "thu"));
			kiem("chet trong ham nguc tam hoac duoi day the gioi: khong giu", !DiChuyen.veDuoc(ham, 64, w.getMinY()) && !DiChuyen.veDuoc(w.dimension(), w.getMinY() - 0.5, w.getMinY())
				&& DiChuyen.veDuoc(w.dimension(), w.getMinY(), w.getMinY()), "");
			p.dat(dau);
			DiChuyen.QUAY_LAI.put(p.getUUID(), new DiChuyen.Diem(ham, dau, 0, 0, System.currentTimeMillis(), true));
			go(p, "dq quaylai");
			var d = DiChuyen.QUAY_LAI.get(p.getUUID());
			kiem("cho chet o chieu khong con: tu choi, con diem nhung thoi giu", p.nghe("không còn nữa") && d != null && !d.chet() && !DiChuyen.dangDi(p.getUUID()), d);
			DiChuyen.QUAY_LAI.put(p.getUUID(), new DiChuyen.Diem(w.dimension(), dau, 0, 0, System.currentTimeMillis(), true));
			tranThu = true;
			go(p, "dq quaylai");
			tranThu = false;
			kiem("dang co tran: tu choi nhung van giu cho chet", p.nghe("trận đánh") && DiChuyen.choChet(p.getUUID()), "");
			// chết dưới đáy vực
			p.dat(new Vec3(dau.x, w.getMinY() - 20, dau.z));
			DiChuyen.khiChet(p);
			p.dat(dau);
			d = DiChuyen.QUAY_LAI.get(p.getUUID());
			kiem("chet duoi day vuc: ghi diem, khong giu", d != null && !d.chet() && d.cho().y < w.getMinY(), d);
			// chỗ chết còn giữ lúc chết, tới lúc quay lại mới biết không đứng được
			DiChuyen.QUAY_LAI.put(p.getUUID(), new DiChuyen.Diem(w.dimension(), d.cho(), 0, 0, System.currentTimeMillis(), true));
			go(p, "dq quaylai");
			doiDi(p);
		});
		VIEC.add(() -> {
			var d = DiChuyen.QUAY_LAI.get(p.getUUID());
			kiem("cho chet khong dung duoc: tu choi, con diem nhung thoi giu", p.position().equals(dau) && p.nghe("nguy hiểm") && d != null && !d.chet(), d);
			p.dat(dau.add(2, 0, 2));
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			var d = DiChuyen.QUAY_LAI.get(p.getUUID());
			boolean ve = p.tin.stream().anyMatch(t -> t.contains("Đã về Căn cứ"));
			kiem("sau do /nha ghi cho vua roi, khong hua ve cho chet", ve && !p.nghe("chỗ vừa chết") && d != null && !d.chet() && d.cho().distanceTo(dau.add(2, 0, 2)) < 0.1, d);
			// công tắc Quay lại đang tắt: vẫn giữ điểm nhưng không hứa
			p.dat(dau);
			DiChuyen.khiChet(p);
			CongTac.dat("g4.quaylai", false);
			go(p, "nha");
			doiDi(p);
		});
		VIEC.add(() -> {
			CongTac.dat("g4.quaylai", true);
			boolean ve = p.tin.stream().anyMatch(t -> t.contains("Đã về Căn cứ"));
			kiem("g4.quaylai tat: /nha khong hua cau Quay lai, diem van con", ve && !p.nghe("chỗ vừa chết") && DiChuyen.choChet(p.getUUID()), "");
			DiChuyen.QUAY_LAI.remove(p.getUUID());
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
				kiem("Quay lai sau khi mod raid dua ve can cu", DiChuyen.quayLaiDuoc(p), p.position() + " " + p.tin);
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
		// ---- đang gục (mod Hardcore Revival): không tự đi, không bị đưa đi; bạn thì tới cứu được
		VIEC.add(() -> {
			Nguoi q = new Nguoi(w, "KiemBan");
			q.dat(dau.add(0, 0, 3));
			p.dat(dau);
			DiChuyen.QUAY_LAI.put(p.getUUID(), new DiChuyen.Diem(w.dimension(), dau.add(2, 0, 2), 0, 0, System.currentTimeMillis()));
			var cu = LenhNguoiChoi.dsNguoi;
			LenhNguoiChoi.dsNguoi = x -> List.of(p, q);
			try {
				kiem("may thu co mod Hardcore Revival", Guc.ep(p, true), "");
				List<String> hongLenh = new ArrayList<>();
				for (String l : new String[] {"nha", "dq quaylai", "dq toi KiemBan", "tp KiemBan", "wits", "trigger fs.menu"}) {
					go(p, l);
					if (DiChuyen.dangDi(p.getUUID()) || !p.position().equals(dau) || p.tin.size() != 1 || !p.nghe(Guc.CHUA_DUNG)) hongLenh.add(l);
				}
				kiem("dang guc: /nha, Quay lai, Toi ban, /tp va lenh cua hop thoai deu tu choi", hongLenh.isEmpty(), "sai " + hongLenh);
				p.tin.clear();
				go(q, "tp KiemNha");
				kiem("toi cho ban dang guc de cuu thi duoc, trong tam voi 3 khoi", q.distanceTo(p) <= 3 && !q.nghe(Guc.CHUA_DUNG) && p.position().equals(dau), q.distanceTo(p));
				kiem("guc khong tinh la chet: diem Quay lai con nguyen", !DiChuyen.choChet(p.getUUID()) && DiChuyen.quayLaiDuoc(p), "");
			} finally {
				LenhNguoiChoi.dsNguoi = cu;
				Guc.ep(p, false);
			}
			go(p, "nha");
			sau(10);
		});
		VIEC.add(() -> {
			Guc.ep(p, true); // gục giữa lúc đếm 3 giây
			sau(80);
		});
		VIEC.add(() -> {
			kiem("guc giua luc dem /nha: huy, khong bi keo ve", !DiChuyen.dangDi(p.getUUID()) && p.position().equals(dau) && p.nghe("vừa gục"), p.position() + " " + p.tin);
			Guc.ep(p, false);
			DiChuyen.QUAY_LAI.remove(p.getUUID());
			// đòn chí mạng lúc có bạn trên mạng: chỉ gục, không ghi chỗ chết
			p.setHealth(p.getMaxHealth());
			p.damageCooldownTime = 0;
			p.hurtServer(w, w.damageSources().generic(), 1000);
			kiem("don chi mang chi lam guc: chua ghi cho chet", Guc.dangGuc(p) && !DiChuyen.QUAY_LAI.containsKey(p.getUUID()), p.getHealth());
			Guc.ep(p, false);
			p.setHealth(p.getMaxHealth());
			p.removeAllEffects();
		});
		VIEC.add(() -> {
			// hết giờ gục vì quái đánh, bậc độ khó 10, mặc đủ bộ netherite Bảo vệ IV: vẫn phải chết thật, máu không thành NaN.
			// Con quái phải có trong thế giới thì các mod cấp quái mới nhân sát thương của nó.
			var ke = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
			ke.setPos(dau.add(0, 0, 3));
			w.addFreshEntity(ke);
			Nguoi g = new Nguoi(w, "KiemGiap");
			g.dat(dau);
			var baoVe = w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
			Map.of(EquipmentSlot.HEAD, Items.NETHERITE_HELMET, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, EquipmentSlot.FEET, Items.NETHERITE_BOOTS, EquipmentSlot.OFFHAND, Items.SHIELD).forEach((o, mon) -> {
				ItemStack x = new ItemStack(mon);
				if (o != EquipmentSlot.OFFHAND) x.enchant(baoVe, 4);
				g.setItemSlot(o, x);
				x.forEachModifier(o, (a, m) -> { // người giả không có tick nên tự gắn chỉ số của đồ
					if (g.getAttribute(a) != null) g.getAttribute(a).addOrUpdateTransientModifier(m);
				});
			});
			DoKho.epBac(10);
			Guc.ep(g, true);
			g.setHealth(0.5f);
			g.damageCooldownTime = 0;
			g.hurtServer(w, new DamageSource(w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SatThuong.HET_GIO_GUC), ke), Float.MAX_VALUE);
			ke.discard();
			DoKho.epBacTheGioi(0); // giây sau tự tính lại
			kiem("het gio guc: bac kho cao, mac giap phu phep van chet that", g.isDeadOrDying(), "con " + g.getHealth() + " mau");
			DiChuyen.QUAY_LAI.remove(g.getUUID());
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
			boolean coNoc = !VungBaoVe.gan(w, o.above(40), 0);
			Files.writeString(f, "{\"vung\":[{\"chieu\":\"minecraft:overworld\",\"tu\":[" + (o.getX() - 2) + ",-64," + (o.getZ() - 2) + "],\"den\":[" + (o.getX() + 2) + ",319," + (o.getZ() + 2) + "]}]}");
			VungBaoVe.docNha(f);
			VungBaoVe.gop();
			kiem("vung khai toi y 319 thi khong co noc, vung khai thap hon van co noc", coNoc && VungBaoVe.gan(w, o.atY(1000), 0) && VungBaoVe.gan(w, o, 0), "");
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
			VungBaoVe.doc(); // trả lại tệp cấu hình thật
			Bridge.LOG.info("[TuKiem] XONG G4: {} dat, {} HONG", dat, hong);
		});
	}

	private static DiChuyen.Diem diem(ServerLevel w, Vec3 v, long cuMs) {
		return new DiChuyen.Diem(w.dimension(), v, 0, 0, System.currentTimeMillis() - cuMs, false);
	}

	private static String vungJson(BlockPos o) {
		return "{\"vung\":[{\"chieu\":\"minecraft:overworld\",\"tu\":[" + (o.getX() - 2) + "," + (o.getY() - 2) + "," + (o.getZ() - 2) + "],\"den\":["
			+ (o.getX() + 2) + "," + (o.getY() + 2) + "," + (o.getZ() + 2) + "]}]}";
	}
}
