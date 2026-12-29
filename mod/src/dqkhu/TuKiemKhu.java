package dqkhu;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.LenhChoi;
import dqchung.ManHinh;
import dqchung.SuatTai;
import dqquai.XepHang;
import dqchung.Man;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm trọn vòng qua đường người chơi (lệnh /khu, nút của màn, chuột phải vào thực thể), chỉ có trên server thử (cần Carpet):
 * lệnh dq15-tukiem-khu, kết quả ở log, dòng [Thu].
 */
final class TuKiemKhu {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "KhuTronVong";
	private static final BanCo.O O1 = new BanCo.O(1, 0);
	private static final BanCo.O O2 = new BanCo.O(0, 1);
	private static final BanCo.O O3 = new BanCo.O(-1, -1);
	private static final Set<String> LOAI = Set.of("the", "dong", "thanh", "muc");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	/** Dòng lệnh trả về (kể cả báo lỗi) của lệnh chạy gần nhất. */
	private static final List<String> NGHE = new ArrayList<>();
	private static int dem;
	private static int dat;
	private static int hong;
	private static int soMan;
	private static String manSai = "";
	/** Một bước tiền đề của nhánh đang chạy đã hỏng: bỏ các bước còn lại của nhánh. */
	private static boolean dut;
	/** Đang dọn cuối bài: bước nào cũng phải chạy. */
	private static boolean dangDon;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	/** Mọi thứ bài thử tráo đổi, để trả lại nguyên. */
	private record Cu(boolean khu, boolean quai, boolean phuc, boolean suattai, BanCo.So so, Path tep, Function<String, List<int[]>> vung,
		Function<String, List<int[]>> may, Function<String, List<int[]>> congTrinh, Re.Nha nha, Re.Vung vungGan, BooleanSupplier raid, BooleanSupplier trang,
		BooleanSupplier van, BiPredicate<ServerLevel, BlockPos> boss, DoubleSupplier nhip, Predicate<SuatTai.The> duoc, double tua) {}

	private TuKiemKhu() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			// quái đứng yên: số đòn trong bài chỉ do bài thử tạo ra
			if (!VIEC.isEmpty() && TranKhu.dang != null) TranKhu.dang.quai.values().forEach(m -> m.setNoAi(true));
			while (!VIEC.isEmpty()) {
				boolean xong = true;
				try {
					xong = VIEC.peek().chay(dem++);
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					dut = true;
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-khu")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				soMan = 0;
				manSai = "";
				dut = false;
				dangDon = false;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} khu: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	/** Câu tiền đề: hỏng thì ngắt nhánh. */
	private static boolean phai(String ten, boolean ok, Object thay) {
		kiem(ten, ok, thay);
		if (!ok) dut = true;
		return ok;
	}

	private static boolean bo() {
		return dut && !dangDon;
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			if (!bo()) v.chay();
			return true;
		});
	}

	private static void cho(int tick) {
		VIEC.add(i -> bo() || i >= tick);
	}

	/** Đợi tới khi điều kiện đúng; quá hạn thì in HONG rồi đi tiếp. */
	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(i -> {
			if (bo() || x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			phai("qua han " + toiDa + " tick: " + ten, false, i);
			return true;
		});
	}

	private static void chay(MinecraftServer s, CommandSourceStack nguon, String lenh) {
		NGHE.clear();
		CommandSource nghe = new CommandSource() {
			@Override
			public void sendSystemMessage(Component c) {
				NGHE.add(c.getString());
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
		s.getCommands().performPrefixedCommand(nguon.withSource(nghe), lenh);
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		chay(s, s.createCommandSourceStack(), lenh);
	}

	/** Người chơi gõ lệnh. */
	private static void go(ServerPlayer p, String lenh) {
		chay(p.level().getServer(), p.createCommandSourceStack(), lenh);
	}

	/** Màn phím G (dựng bằng hàm của dqduan, gọi phản chiếu) có nút id "khu" không. */
	private static boolean coNutKhu(ServerPlayer p) throws Exception {
		Method m = Class.forName("dqduan.Viec").getDeclaredMethod("man", ServerPlayer.class);
		m.setAccessible(true);
		for (JsonElement n : JsonParser.parseString(((Man) m.invoke(null, p)).json()).getAsJsonObject().getAsJsonArray("nut")) {
			if (n.getAsJsonObject().get("id").getAsString().equals("khu")) return true;
		}
		return false;
	}

	/** Dữ liệu người chơi đang nằm trên đĩa, dạng chữ. */
	private static String trenDia(MinecraftServer s, UUID u) throws IOException {
		return NbtIo.readCompressed(s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(u + ".dat"), NbtAccounter.unlimitedHeap()).toString();
	}

	private static void camTen(ServerPlayer p, String ten) {
		ItemStack x = new ItemStack(Items.STICK);
		x.set(DataComponents.CUSTOM_NAME, Component.literal(ten));
		p.setItemInHand(InteractionHand.MAIN_HAND, x);
	}

	/** Soát màn vừa dựng: chỉ bốn loại khối, dưới 30.000 byte. */
	private static String man() {
		String json = ManKhu.jsonCuoi;
		soMan++;
		if (json.getBytes(StandardCharsets.UTF_8).length >= 30_000) manSai = "dai " + json.length();
		for (JsonElement k : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("khoi")) {
			String loai = k.getAsJsonObject().get("loai").getAsString();
			if (!LOAI.contains(loai)) manSai = "loai " + loai;
		}
		return json;
	}

	private static List<Entity> vat(ServerLevel w, BlockPos p, EntityType<?> loai) {
		return w.getEntities((Entity) null, new AABB(p).inflate(0.2, 1.8, 0.2), e -> e.entityTags().contains(Re.THE) && e.getType() == loai && !e.isRemoved());
	}

	private static boolean coCham(ServerLevel w, BlockPos p) {
		return vat(w, p, EntityTypes.INTERACTION).size() == 1;
	}

	/** Chuột phải vào chỗ bấm ở p bằng tay đang cầm. */
	private static boolean cham(ServerPlayer a, BlockPos p) {
		ServerLevel w = a.level();
		List<Entity> ds = vat(w, p, EntityTypes.INTERACTION);
		if (ds.size() != 1) return false;
		Entity e = ds.getFirst();
		return UseEntityCallback.EVENT.invoker().interact(a, w, InteractionHand.MAIN_HAND, e, new EntityHitResult(e)) == InteractionResult.SUCCESS;
	}

	private static void cam(ServerPlayer p, Item mon, int so) {
		p.setItemInHand(InteractionHand.MAIN_HAND, so == 0 ? ItemStack.EMPTY : new ItemStack(mon, so));
	}

	private static void tayKhong(ServerPlayer p) {
		cam(p, Items.AIR, 0);
	}

	/** Cầm từng chồng đầy chuột phải cho tới đủ canX10 điểm; true nếu lần nào cũng nhận và chồng cuối chỉ mất đúng phần cần. */
	private static boolean nap(ServerPlayer p, BlockPos cho, Item mon, int canX10) {
		ItemStack mau = new ItemStack(mon);
		int so = Math.ceilDiv(canX10, GopHang.diem(mau)), chong = mau.getMaxStackSize(), lan = Math.ceilDiv(so, chong);
		for (int k = 0; k < lan; k++) {
			cam(p, mon, chong);
			if (!cham(p, cho)) return false;
		}
		return p.getMainHandItem().getCount() == lan * chong - so;
	}

	private static void khoi(ServerLevel w, BlockPos p, BlockState st) {
		CU.putIfAbsent(p, w.getBlockState(p));
		w.setBlock(p, st, 18);
	}

	private static void dua(ServerPlayer p, BlockPos o) {
		p.teleportTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
	}

	private static void xoay(ServerPlayer p) {
		p.setYRot((p.getYRot() + 7) % 360);
	}

	private static Object tinhHoc(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	/** Một đòn của p lên một quái lính của trận. */
	private static boolean danh(ServerPlayer p) {
		if (TranKhu.dang == null) return false;
		Mob m = TranKhu.dang.quai.values().stream().filter(x -> x.isAlive() && x != TranKhu.dang.boss).findFirst().orElse(null);
		if (m == null) return false;
		m.damageCooldownTime = 0;
		m.setHealth(m.getMaxHealth());
		return m.hurtServer((ServerLevel) m.level(), p.damageSources().playerAttack(p), 1);
	}

	private static boolean xong(BanCo.O o, int i, String cach) {
		BanCo.ReSo r = BanCo.oSo(o).re.get(i);
		return r.xong && r.cach.equals(cach);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		/* Mặt sàn thử trên cao. */
		BlockPos san = new BlockPos(sinh.getX() + 6, Math.min(sinh.getY() + 60, w.getMaxY() - 60), sinh.getZ() + 6);
		BlockPos dung = san.above(), re0 = dung.east(3), re1 = dung.west(3), re2 = dung.south(14), re3 = dung.north(14), re4 = dung.west(14);
		BlockPos cot = san.offset(-6, 0, 6), den = cot.above(12), ke = cot.east(2).above(11), lua = re2.east(3);
		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN);
		Cu[] cu = new Cu[1];
		Path[] tam = new Path[1];
		Object[] buGoc = new Object[1];
		Mob[] quai = new Mob[1];
		UUID[] id = new UUID[1];
		long[] tt = new long[1];
		double[] so = new double[1];
		int[] lan = new int[1];
		/* Đầu mỗi nhánh: bỏ trận, đồng hồ thử còn sót của nhánh trước; thiếu người giả thì bỏ luôn. */
		Runnable nhanh = () -> VIEC.add(i -> {
			dut = a.get() == null;
			TranKhu.huyHet();
			Tinh.heSoThu = 1;
			return true;
		});

		lam(() -> {
			tam[0] = Files.createTempDirectory("dq-khu");
			boolean khu = CongTac.bat("khu");
			CongTac.dat("khu", true); // khoá con chỉ đọc đúng khi khoá cha bật
			boolean q = CongTac.bat("khu.quai"), ph = CongTac.bat("khu.phuc");
			cu[0] = new Cu(khu, q, ph, CongTac.bat("suattai"), BanCo.so, BanCo.tep, BanCo.cacVung, BanCo.hopMay, BanCo.hopCongTrinh, Re.ganNha, Re.vungGan,
				TranKhu.raidBan, TranKhu.trangMau, TranKhu.vanKhep, TranKhu.bossGan, TranKhu.nhipMs, TranKhu.duocChay, TranKhu.tua);
			CongTac.dat("khu", false);
			TranKhu.huyHet();
			TranKhu.CHO.clear();
			Tinh.xoaHet();
			Re.goHet();
			HaiDang.goHet();
			BanCo.tep = tam[0].resolve("khu.json");
			BanCo.so = new BanCo.So();
			BanCo.cacVung = c -> List.of();
			BanCo.hopMay = c -> List.of();
			BanCo.hopCongTrinh = c -> List.of();
			Re.ganNha = (lv, p, r) -> null;
			Re.vungGan = (lv, p, r) -> false;
			TranKhu.raidBan = () -> false;
			TranKhu.trangMau = () -> false;
			TranKhu.vanKhep = () -> false;
			TranKhu.bossGan = (lv, p) -> false;
			TranKhu.nhipMs = () -> 0;
			TranKhu.duocChay = t -> true;
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			CU.clear();
			lenhMc(s, "player " + TEN + " spawn at " + (sinh.getX() + 0.5) + " " + (sinh.getY() + 1) + " " + (sinh.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		doi("nguoi gia vao", 400, () -> a.get() != null);
		lam(() -> {
			for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) khoi(w, san.offset(x, 0, z), Blocks.STONE.defaultBlockState());
			id[0] = a.get().getUUID();
			a.get().addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4, false, false));
			dua(a.get(), dung);
		});
		cho(40);

		// ---- công tắc tắt: không lệnh, không nút, không thực thể, không tệp ----
		lam(() -> {
			ServerPlayer p = a.get();
			buGoc[0] = XepHang.bu;
			int truoc = ManKhu.lanKhu;
			go(p, "khu");
			kiem("tat: /khu nhu lenh la, khong goi y", ManKhu.lanKhu == truoc && !NGHE.isEmpty() && !LenhChoi.co("khu") && !LenhChoi.goiY().contains("khu"), NGHE);
			ManHinh.mo(p, "viec");
			go(p, "dq bam viec khu");
			kiem("tat: khong nut o phim G", ManKhu.lanKhu == truoc && !coNutKhu(p), ManKhu.lanKhu - truoc);
			BanCo.khoiTao(s);
			BanCo.luu();
		});
		cho(30);
		lam(() -> {
			int n = w.getEntities((Entity) null, new AABB(san).inflate(48, 32, 48), e -> e.entityTags().contains(Re.THE)).size();
			kiem("tat: khong thuc the, khong khu.json", n == 0 && !BanCo.so.daKhoiTao && !Files.exists(BanCo.tep), n + " " + Files.exists(BanCo.tep));

			// ---- bật ----
			CongTac.dat("khu", true);
			CongTac.dat("khu.phuc", true);
			CongTac.dat("khu.quai", false);
			CongTac.dat("suattai", false);
			BanCo.datTam(sinh.getX() - CauHinh.canhO, sinh.getZ());
			BanCo.khoiTao(s);
			BlockPos[][] cho = {{re0, re1}, {re2, re3}, {re4, re4.south(14)}};
			BanCo.O[] ds = {O1, O2, O3};
			for (int k = 0; k < 3; k++) for (int i = 0; i < 2; i++) {
				BanCo.ReSo r = BanCo.oSo(ds[k]).re.get(i);
				r.x = cho[k][i].getX();
				r.y = cho[k][i].getY();
				r.z = cho[k][i].getZ();
			}
			BanCo.oSo(new BanCo.O(-1, 0)).sang = "san";
			BanCo.oSo(new BanCo.O(0, -1)).sang = "san";
			quai[0] = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		});
		doi("Re duoc dung", 200, () -> coCham(w, re0) && coCham(w, re1) && coCham(w, re2));
		lam(() -> {
			ServerPlayer p = a.get();
			so[0] = HeSoMoi.gay(p, quai[0]);
			int truoc = ManKhu.lanKhu;
			go(p, "khu");
			String m = man();
			kiem("bat: /khu mo man", ManKhu.lanKhu == truoc + 1 && LenhChoi.goiY().contains("khu"), NGHE);
			kiem("ban do 5x5 va thanh o sang", m.contains("□ ■ ■ □ □") && m.contains("Ô đã sáng 2/24"), m);
			kiem("chua don Re nao: chi cach tim va ba cach don", m.contains("Tìm Rễ") && !m.contains("Đèn Lồng") && !m.contains("Phúc") && !m.contains("Hải Đăng"), m);
		});
		cho(6);
		lam(() -> {
			int truoc = ManKhu.lanKhu;
			ManHinh.mo(a.get(), "viec");
			go(a.get(), "dq bam viec khu");
			kiem("bat: nut o phim G mo man khu", ManKhu.lanKhu == truoc + 1, ManKhu.lanKhu - truoc);
			kiem("bat: man phim G co nut khu", coNutKhu(a.get()), "");
		});

		// ---- Đèn cấp 3 chỉ hướng Rễ ----
		lam(() -> {
			HoSo.ghiSo(a.get(), "khu.den", 3);
			dua(a.get(), dung.east(9));
			ManKhu.huongCuoi = "";
		});
		cho(25);
		lam(() -> {
			kiem("Den cap 3: dong huong toi Re gan nhat", ManKhu.huongCuoi.equals("Rễ: tây, 6 khối"), ManKhu.huongCuoi);
			// Rễ ở ô chưa mở được nằm gần hơn: không được chỉ tới đó
			var khoaO = BanCo.so.o.entrySet().stream().filter(e -> !e.getValue().re.isEmpty() && e.getValue().sang.isEmpty() && !BanCo.moDuoc(e.getKey())).findFirst();
			ManKhu.huongCuoi = "";
			khoaO.ifPresent(e -> {
				BanCo.ReSo r = e.getValue().re.getFirst();
				int rx = r.x, rz = r.z;
				r.x = a.get().blockPosition().getX() + 2;
				r.z = a.get().blockPosition().getZ();
				ManKhu.chiHuong(a.get());
				r.x = rx;
				r.z = rz;
			});
			kiem("Den cap 3: khong chi toi Re cua o chua mo duoc", khoaO.isPresent() && ManKhu.huongCuoi.equals("Rễ: tây, 6 khối"), khoaO.isPresent() + " " + ManKhu.huongCuoi);
			HoSo.ghiSo(a.get(), "khu.den", 0);
			ManKhu.huongCuoi = "";
		});
		cho(25);
		lam(() -> {
			kiem("Den duoi cap 3: khong chi huong", ManKhu.huongCuoi.isEmpty(), ManKhu.huongCuoi);
			dua(a.get(), dung);

			// ---- ngày bù của quái ----
			CauHinh.buNgay = new int[] {3, 10};
			CongTac.dat("khu.quai", true);
		});
		cho(25);
		lam(() -> {
			int[] thay = new int[3];
			BanCo.O[] ds = {O1, new BanCo.O(2, 0), new BanCo.O(-1, 0)};
			for (int k = 0; k < 3; k++) {
				quai[0].snapTo(BanCo.gocX(ds[k].i()) + CauHinh.canhO / 2 + 0.5, dung.getY(), BanCo.gocZ(ds[k].j()) + CauHinh.canhO / 2 + 0.5, 0, 0);
				thay[k] = XepHang.bu.applyAsInt(quai[0]);
			}
			kiem("khu.quai: bu theo vanh, o sang 0", thay[0] == 3 && thay[1] == 10 && thay[2] == 0, thay[0] + " " + thay[1] + " " + thay[2]);
			CongTac.dat("khu.quai", false);
		});
		cho(25);
		lam(() -> {
			ToIntFunction<Entity> bu = XepHang.bu;
			kiem("tat khu.quai: bu ve mac dinh", bu == buGoc[0] && bu.applyAsInt(quai[0]) == 0, bu.applyAsInt(quai[0]));
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			quai[0].snapTo(dung.getX() + 0.5, dung.getY(), dung.getZ() + 0.5, 0, 0);
		});

		// ---- ô (1,0): Chiến, Cống, Thủ Khu, Hải Đăng ----
		nhanh.run();
		lam(() -> {
			ServerPlayer p = a.get();
			tayKhong(p);
			boolean c = cham(p, re0);
			String m = man();
			kiem("chuot phai tay khong mo man Re", c && m.contains("\"khure\"") && m.contains("chien:1_0_0") && m.contains("tinh:1_0_0") && m.contains("còn thiếu 600 điểm"), m);
			dua(p, dung.west(9));
			ManKhu.loiCuoi = "";
			go(p, "dq bam khure chien:1_0_0");
			kiem("dung xa Re qua 8 khoi bi tu choi", TranKhu.dang == null && ManKhu.loiCuoi.startsWith("Lại gần"), ManKhu.loiCuoi);
			dua(p, dung);
		});
		cho(6);
		lam(() -> {
			TranKhu.tua = 10;
			tt[0] = HoSo.tanTinh(a.get());
			go(a.get(), "dq bam khure chien:1_0_0");
			phai("nut Chien mo tran", TranKhu.dang != null && !TranKhu.dang.thu, ManKhu.loiCuoi);
		});
		doi("co quai", 200, () -> danh(a.get()));
		doi("tran Chien xong", 600, () -> TranKhu.dang == null);
		lam(() -> {
			long them = HoSo.tanTinh(a.get()) - tt[0];
			if (!phai("Re dau xong bang Chien", xong(O1, 0, "chien") && them == CauHinh.ttRe[0], "+" + them)) return;
			ManKhu.loiCuoi = "";
			go(a.get(), "dq bam khure chien:1_0_0");
			kiem("nut cu bi tu choi", TranKhu.dang == null && ManKhu.loiCuoi.startsWith("Nút này cũ"), ManKhu.loiCuoi);
		});
		cho(6);

		// ---- màn sau Rễ đầu, nút Nâng ----
		lam(() -> {
			ServerPlayer p = a.get();
			p.setExperienceLevels(30);
			HoSo.congTanTinh(p, 500, "khu");
			go(p, "khu");
			String m = man();
			kiem("sau Re dau: co Hai Dang, Den, phuc", m.contains("Hải Đăng") && m.contains("Đèn Lồng cấp 0/5") && m.contains("Phúc theo số ô sáng") && !m.contains("Tìm Rễ"), m);
			go(p, "dq bam khu nang");
			man();
			kiem("nut Nang len cap", Den.cap(p) == 1, ManKhu.loiCuoi);
			HoSo.ghiSo(p, "khu.den", 0);

			// ---- Cống ----
			boolean c = nap(p, re1, Items.BLAZE_ROD, CauHinh.congDiem * 10 * BanCo.oSo(O1).sau);
			phai("Cong bang chuot phai cam hang", c && xong(O1, 1, "cong"), BanCo.oSo(O1).re.get(1).diem + " diem, con " + p.getMainHandItem().getCount());
		});
		doi("o Thu Khu hien o cho Re cuoi", 100, () -> Re.oThuKhu(BanCo.oSo(O1), 1) && coCham(w, re1));
		cho(30);

		// ---- Thủ Khu, máu kẹp trần ----
		lam(() -> {
			ServerPlayer p = a.get();
			kiem("o Thu Khu khong bi go o nhip sau", coCham(w, re1) && !coCham(w, re0), vat(w, re1, EntityTypes.INTERACTION).size());
			TranKhu.tua = 1;
			tayKhong(p);
			boolean c = cham(p, re1);
			if (!phai("chuot phai o Thu Khu mo nut goi", c && man().contains("thu:1_0_1"), ManKhu.jsonCuoi)) return;
			go(p, "dq bam khure thu:1_0_1");
			Mob boss = TranKhu.dang == null ? null : TranKhu.dang.boss;
			double tran = ((RangedAttribute) Attributes.MAX_HEALTH.value()).getMaxValue();
			if (!phai("goi duoc Thu Khu", boss != null, ManKhu.loiCuoi)) return;
			// một người, vành 1: máu tính ra là thuKhuMau[0]; trần thật đọc lúc chạy
			kiem("mau Thu Khu = min(mau tinh ra, tran)", boss.getAttribute(Attributes.MAX_HEALTH).getBaseValue() == Math.min(CauHinh.thuKhuMau[0], tran),
				boss.getMaxHealth() + " / " + tran);
			kiem("ham kep mau voi tran gia 1024", TranKhu.kepMau(5000, 1024) == 1024 && TranKhu.kepMau(150, 1024) == 150, TranKhu.kepMau(5000, 1024));
			boss.setHealth(boss.getMaxHealth() - 10);
			float con = boss.getHealth();
			EntityType<? extends Mob> loaiMoi = boss.getType() == EntityTypes.DROWNED ? EntityTypes.ZOMBIE : EntityTypes.DROWNED;
			Mob moi = boss.convertTo(loaiMoi, ConversionParams.single(boss, true, true), x -> {});
			if (!phai("Thu Khu hoa loai: tran nhan con moi", moi != null && TranKhu.dang != null && TranKhu.dang.boss == moi, moi)) return;
			kiem("con moi giu phong to, mau con lai, the, khong roi do", Math.abs(moi.getAttributeValue(Attributes.SCALE) - 1.6) < 0.01 && Math.abs(moi.getHealth() - con) < 0.5f
				&& moi.entityTags().contains(TranKhu.THE) && moi.getLootTable().map(x -> x.identifier().toString()).orElse("").equals("minecraft:empty"),
				moi.getScale() + " " + moi.getHealth() + "/" + con + " " + moi.getLootTable());
			quai[0] = moi;
		});
		cho(30);
		lam(() -> {
			Mob boss = quai[0];
			if (!phai("sau hoa loai tran khong tan", TranKhu.dang != null && TranKhu.dang.boss == boss && !boss.isRemoved(), boss.isRemoved())) return;
			// đường tính của MCEndgame lấy sát thương gốc của người đánh, không lấy con số truyền vào: nâng gốc trong đúng một đòn
			var st = a.get().getAttribute(Attributes.ATTACK_DAMAGE);
			double gocCu = st.getBaseValue();
			st.setBaseValue(10_000);
			boss.damageCooldownTime = 0;
			boss.setHealth(1);
			boss.hurtServer(w, a.get().damageSources().playerAttack(a.get()), 10_000);
			st.setBaseValue(gocCu);
		});
		doi("Thu Khu chet", 100, () -> TranKhu.dang == null && BanCo.oSo(O1).thu);
		cho(30);

		// ---- Hải Đăng ----
		lam(() -> {
			kiem("ha Thu Khu xong thi o bien mat", !coCham(w, re1), vat(w, re1, EntityTypes.INTERACTION).size());
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			for (int y = 1; y <= 11; y++) khoi(w, cot.above(y), Blocks.STONE.defaultBlockState());
			khoi(w, den, Blocks.SEA_LANTERN.defaultBlockState());
			khoi(w, ke, Blocks.STONE.defaultBlockState());
			ServerPlayer p = a.get();
			go(p, "khu");
			kiem("man co nut Dung Hai Dang", man().contains("dat:1_0"), ManKhu.jsonCuoi);
			dua(p, ke.above());
			go(p, "dq bam khu dat:1_0");
			BanCo.DenSo d = BanCo.oSo(O1).den;
			phai("nut dung Hai Dang", d != null && d.y == den.getY(), d == null ? "chua dung" : d.y);
		});
		cho(30);
		lam(() -> {
			kiem("thuc the Hai Dang khong bi bo don xoa", coCham(w, den) && vat(w, den, EntityTypes.TEXT_DISPLAY).size() == 1,
				vat(w, den, EntityTypes.INTERACTION).size() + " " + vat(w, den, EntityTypes.TEXT_DISPLAY).size());
			ServerPlayer p = a.get();
			int x = sinh.getX() + 300, z = sinh.getZ();
			w.getChunk(x >> 4, z >> 4);
			p.teleportTo(x + 0.5, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
		});
		doi("di xa thi go Hai Dang", 100, () -> vat(w, den, EntityTypes.INTERACTION).isEmpty());
		lam(() -> dua(a.get(), ke.above()));
		doi("ve thi dung lai Hai Dang", 200, () -> coCham(w, den));
		cho(60);
		lam(() -> {
			kiem("go roi dung lai: dung mot bo", coCham(w, den) && vat(w, den, EntityTypes.TEXT_DISPLAY).size() == 1,
				vat(w, den, EntityTypes.INTERACTION).size() + " " + vat(w, den, EntityTypes.TEXT_DISPLAY).size());
			ServerPlayer p = a.get();
			boolean c = nap(p, den, Items.BLAZE_ROD, CauHinh.haiDangDiem * 10 * BanCo.oSo(O1).sau);
			double sau = HeSoMoi.gay(p, quai[0]);
			kiem("mot o tron vong: o sang", c && BanCo.oSo(O1).sang.equals("thap") && BanCo.soSang() == 3, BanCo.oSo(O1).sang + " " + BanCo.soSang());
			kiem("o sang thi phuc doi", so[0] == 0 && Math.abs(sau - 0.01) < 1e-9, so[0] + " -> " + sau);
			for (int y = 1; y <= 12; y++) khoi(w, cot.above(y), Blocks.AIR.defaultBlockState());
			khoi(w, ke, Blocks.AIR.defaultBlockState());
		});

		// ---- ô (0,1): Tĩnh, Cống, ổ Thủ Khu dời ----
		nhanh.run();
		lam(() -> {
			ServerPlayer p = a.get();
			khoi(w, lua, Blocks.CAMPFIRE.defaultBlockState());
			p.getInventory().clearContent();
			dua(p, dung.south(11));
			tt[0] = HoSo.tanTinh(p);
			Tinh.heSoThu = 20;
			boolean man = cham(p, re2) && man().contains("tinh:0_1_0");
			go(p, "dq bam khure tinh:0_1_0");
			phai("nut Tinh mo duoc", man, ManKhu.jsonCuoi);
		});
		int[] moc = {120, 240};
		for (int k = 0; k < 2; k++) {
			Item cui = k == 0 ? Items.OAK_LOG : Items.STICK;
			int m = moc[k];
			doi("Tinh toi moc " + m, 300, () -> {
				xoay(a.get());
				return Tinh.giay(O2, 0, id[0]) >= m;
			});
			lam(() -> {
				cam(a.get(), cui, 1);
				kiem("chuot phai cam cui thi them cui o moc " + m, cham(a.get(), re2) && a.get().getMainHandItem().isEmpty(), a.get().getMainHandItem());
			});
		}
		doi("Tinh xong", 300, () -> {
			xoay(a.get());
			return BanCo.oSo(O2).re.get(0).xong;
		});
		lam(() -> {
			long them = HoSo.tanTinh(a.get()) - tt[0];
			kiem("o khac co mot Re don bang Tinh", xong(O2, 0, "tinh") && them == CauHinh.ttRe[0], "+" + them);
			Tinh.heSoThu = 1;
			khoi(w, lua, Blocks.AIR.defaultBlockState());

			// ---- ổ Thủ Khu vướng nhà thì dời ----
			dua(a.get(), dung.north(11));
			boolean c = nap(a.get(), re3, Items.BLAZE_ROD, CauHinh.congDiem * 10 * BanCo.oSo(O2).sau);
			phai("Cong Re thu hai cua o (0,1)", c && xong(O2, 1, "cong"), BanCo.oSo(O2).re.get(1).diem);
		});
		doi("o Thu Khu cua o thu hai", 100, () -> Re.oThuKhu(BanCo.oSo(O2), 1) && coCham(w, re3));
		cho(5);
		lam(() -> {
			ServerPlayer p = a.get();
			BanCo.ReSo r = BanCo.oSo(O2).re.get(1);
			lan[0] = r.lan;
			tayKhong(p);
			cham(p, re3);
			Re.ganNha = (lv, q, le) -> q.getX() == re3.getX() && q.getZ() == re3.getZ() ? "co nha" : null;
			ManKhu.loiCuoi = "";
			go(p, "dq bam khure thu:0_1_1");
			Re.ganNha = (lv, q, le) -> null;
			kiem("o Thu Khu vuong nha thi doi, khong mo tran", TranKhu.dang == null && r.lan == lan[0] + 1 && (r.x != re3.getX() || r.z != re3.getZ())
				&& !BanCo.oSo(O2).thu && ManKhu.loiCuoi.contains("đã dời"), r.lan + " " + ManKhu.loiCuoi);

		});

		// ---- Đèn cấp 5, rồi tắt công tắc giữa trận ----
		nhanh.run();
		lam(() -> {
			ServerPlayer p = a.get();
			HoSo.ghiSo(p, "khu.den", 5);
			dua(p, dung.west(11));
			khoi(w, re4.south(3), Blocks.CAMPFIRE.defaultBlockState());
			khoi(w, re4.east(2).above(19), Blocks.STONE.defaultBlockState());
		});
		doi("Re cua o thu ba", 100, () -> coCham(w, re4));
		cho(6);
		lam(() -> {
			ServerPlayer p = a.get();
			tayKhong(p);
			cham(p, re4);
			go(p, "dq bam khure tinh:-1_-1_0");
		});
		cho(25);
		lam(() -> {
			ServerPlayer p = a.get();
			lan[0] = Tinh.giay(O3, 0, id[0]);
			go(p, "dq bam khure chien:-1_-1_0");
			phai("Den cap 5: vong giu 32 khoi", TranKhu.dang != null && TranKhu.dang.vong == 32, TranKhu.dang == null ? ManKhu.loiCuoi : TranKhu.dang.vong);
			cam(p, Items.COBBLESTONE, 5);
			cham(p, re4);
			kiem("Re dang co tran: khong nhan cong", BanCo.oSo(O3).re.get(0).diem == 0 && p.getMainHandItem().getCount() == 5, BanCo.oSo(O3).re.get(0).diem);
			kiem("Re dang co tran: khong mo Tinh", !Tinh.mo(p, O3, 0), "");
			tayKhong(p);
		});
		cho(45);
		lam(() -> {
			kiem("Re dang co tran: dong ho Tinh dung", lan[0] > 0 && Tinh.giay(O3, 0, id[0]) == lan[0], lan[0] + " -> " + Tinh.giay(O3, 0, id[0]));
			dua(a.get(), re4.east(2).above(20));
			so[0] = TranKhu.dang == null ? 0 : TranKhu.dang.tuoi;
		});
		cho(45);
		lam(() -> {
			kiem("cao hon Re qua 16 khoi khong tinh la co mat", TranKhu.dang != null && TranKhu.dang.trong >= 1 && TranKhu.dang.tuoi == so[0], TranKhu.dang == null ? null : TranKhu.dang.tuoi + " trong " + TranKhu.dang.trong);
			ServerPlayer p = a.get();
			dua(p, re4.east(28));
			so[0] = TranKhu.dang == null ? 0 : TranKhu.dang.tuoi;
		});
		cho(60);
		lam(() -> {
			kiem("cach 28 khoi van tinh la trong vong", TranKhu.dang != null && TranKhu.dang.trong == 0 && TranKhu.dang.tuoi > so[0], TranKhu.dang == null ? null : TranKhu.dang.tuoi);
			CongTac.dat("khu", false);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			AABB vung = new AABB(san).inflate(48, 32, 48);
			int q = w.getEntities((Entity) null, vung, e -> e.entityTags().contains(TranKhu.THE) && e.isAlive()).size();
			int v = w.getEntities((Entity) null, vung, e -> e.entityTags().contains(Re.THE)).size();
			kiem("tat giua tran: don trong 2 giay", TranKhu.dang == null && q == 0 && v == 0 && SuatTai.soDangGiu(SuatTai.Loai.RE) == 0, q + " quai, " + v + " vat");
			kiem("tat giua tran: tien do giu", BanCo.oSo(O1).sang.equals("thap") && xong(O2, 0, "tinh") && xong(O2, 1, "cong") && !BanCo.oSo(O3).re.get(0).xong, "");
			int truoc = ManKhu.lanKhu;
			go(p, "khu");
			go(p, "dq bam khure chien:-1_-1_0");
			kiem("tat giua chung: lenh va nut cu khong lam gi", ManKhu.lanKhu == truoc && TranKhu.dang == null, "");
		});

		// ---- người thoát: sổ và mọi túi cùng lưu ----
		String tenB = TEN + "B";
		Supplier<ServerPlayer> b = () -> s.getPlayerList().getPlayerByName(tenB);
		String vaoB = "player " + tenB + " spawn at " + (sinh.getX() + 0.5) + " " + (sinh.getY() + 1) + " " + (sinh.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival";
		nhanh.run();
		lam(() -> {
			CongTac.dat("khu", false); // hệ đứng yên, sổ chỉ đổi do bài thử
			lenhMc(s, vaoB);
		});
		doi("B vao", 400, () -> b.get() != null);
		cho(20);
		lam(() -> {
			BanCo.luu();
			BanCo.oSo(O1).re.get(0).diem = 777;
			camTen(a.get(), "dq-luu-mot");
			HoSo.ghiSo(a.get(), "khu.thu", 4242);
			lenhMc(s, "player " + tenB + " kill");
		});
		doi("B ra, so duoc ghi", 200, () -> {
			try {
				return b.get() == null && Files.exists(BanCo.tep) && Files.readString(BanCo.tep).contains("777");
			} catch (IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});
		lam(() -> {
			String dia = trenDia(s, id[0]);
			kiem("so doi, nguoi khac thoat: tui va ho so da len dia", dia.contains("dq-luu-mot") && dia.contains("4242"), dia.contains("dq-luu-mot") + " " + dia.contains("4242"));
			lenhMc(s, vaoB);
		});
		doi("B vao lai", 400, () -> b.get() != null);
		cho(20);
		lam(() -> BanCo.luu());
		cho(10);
		lam(() -> {
			Files.delete(BanCo.tep);
			camTen(a.get(), "dq-luu-hai");
			lenhMc(s, "player " + tenB + " kill");
		});
		doi("B ra lan hai", 200, () -> b.get() == null);
		cho(10);
		lam(() -> {
			kiem("so khong doi: nguoi thoat khong ghi gi", !Files.exists(BanCo.tep) && !trenDia(s, id[0]).contains("dq-luu-hai"), Files.exists(BanCo.tep));
			tayKhong(a.get());

			// ---- số ô lấy theo sổ ----
			BanCo.luu();
		});
		cho(10);
		lam(() -> {
			BanCo.So cuSo = BanCo.so;
			int goc = BanCo.gocX(1);
			CauHinh.canhO = 256;
			BanCo.doc();
			kiem("doi canhO sau khoi tao: ranh gioi o giu theo so", !BanCo.so.ngung && BanCo.gocX(1) == goc && BanCo.canhO() == 512, BanCo.gocX(1) + " / " + goc);
			CauHinh.canhO = 512;
			BanCo.so = cuSo;
		});

		// ---- sổ hỏng ----
		BanCo.So[] soGiu = new BanCo.So[1];
		Path[] tepGiu = new Path[1];
		boolean[] khoaTen = new boolean[1];
		nhanh.run();
		lam(() -> {
			soGiu[0] = BanCo.so;
			tepGiu[0] = BanCo.tep;
			khoaTen[0] = CongTac.bat("khoaten");
			CongTac.dat("khoaten", false); // khoá này treo quyền op ở máy chưa xác nhận
			BanCo.tep = tam[0].resolve("hong/khu.json");
			Files.createDirectories(BanCo.tep.getParent());
			Files.writeString(BanCo.tep, "{");
			BanCo.doc();
			CongTac.dat("khu", true);
			go(a.get(), "khu");
			kiem("so hong: man noi ro", man().contains("Sổ Màn Đêm đang hỏng, báo quản trị."), ManKhu.jsonCuoi);
			lenhMc(s, "op " + tenB);
			lan[0] = BanCo.nhacHong;
			lenhMc(s, vaoB);
		});
		doi("quan tri vao", 400, () -> b.get() != null);
		cho(10);
		lam(() -> {
			kiem("so hong: quan tri vao duoc nhac mot lan", BanCo.nhacHong == lan[0] + 1, BanCo.nhacHong - lan[0]);
			lenhMc(s, "deop " + tenB);
			lenhMc(s, "player " + tenB + " kill");
		});
		doi("quan tri ra", 200, () -> b.get() == null);
		VIEC.add(i -> {
			// trả lại cả khi nhánh trên đứt giữa chừng
			if (soGiu[0] != null) lenhMc(s, "deop " + tenB);
			if (soGiu[0] != null) {
				BanCo.so = soGiu[0];
				BanCo.tep = tepGiu[0];
				CongTac.dat("khoaten", khoaTen[0]);
				CongTac.dat("khu", false);
			}
			return true;
		});

		// ---- lệnh op ----
		nhanh.run();
		lam(() -> {
			lenhMc(s, "dq15-khu xem");
			kiem("dq15-khu xem", String.join("\n", NGHE).contains("Ô sáng: 3/24"), NGHE);
			int tx = BanCo.so.tx;
			lenhMc(s, "dq15-khu tam 1 2");
			kiem("tam: da khoi tao thi tu choi", BanCo.so.tx == tx && BanCo.so.daKhoiTao, NGHE);
			lenhMc(s, "dq15-khu khoitao xacnhan");
			long cat;
			try (var ds = Files.list(tam[0])) {
				cat = ds.filter(t -> t.getFileName().toString().startsWith("khu.json.cu-")).count();
			}
			kiem("khoitao xacnhan: cat so cu, giu tam", cat == 1 && !BanCo.so.daKhoiTao && BanCo.so.tx == tx, cat);
			lenhMc(s, "dq15-khu tam 1 2");
			kiem("tam: chua khoi tao thi doi duoc", BanCo.so.tx == 1 && BanCo.so.tz == 2, NGHE);
			kiem("man chi bon loai khoi, duoi 30000 byte", soMan > 0 && manSai.isEmpty(), soMan + " man " + manSai);
		});

		// ---- dọn ----
		VIEC.add(i -> dangDon = true);
		lam(() -> {
			TranKhu.huyHet();
			TranKhu.CHO.clear();
			Tinh.xoaHet();
			Tinh.heSoThu = 1;
			Re.goHet();
			HaiDang.goHet();
			Cu c = cu[0];
			if (c == null) return; // bước đầu hỏng trước khi tráo gì
			BanCo.so = c.so();
			BanCo.tep = c.tep();
			BanCo.cacVung = c.vung();
			BanCo.hopMay = c.may();
			BanCo.hopCongTrinh = c.congTrinh();
			Re.ganNha = c.nha();
			Re.vungGan = c.vungGan();
			TranKhu.raidBan = c.raid();
			TranKhu.trangMau = c.trang();
			TranKhu.vanKhep = c.van();
			TranKhu.bossGan = c.boss();
			TranKhu.nhipMs = c.nhip();
			TranKhu.duocChay = c.duoc();
			TranKhu.tua = c.tua();
			CongTac.dat("suattai", c.suattai());
			CongTac.dat("khu", true);
			CongTac.dat("khu.quai", c.quai());
			CongTac.dat("khu.phuc", c.phuc());
			CongTac.dat("khu", c.khu());
			CauHinh.doc(DqKhu.tepCauHinh());
			ServerPlayer p = a.get();
			if (p != null) {
				p.getInventory().clearContent();
				p.setExperienceLevels(0);
				p.setExperiencePoints(0);
				p.removeAllEffects();
				// xoá cả hồ sơ thử: Tàn Tinh, cấp Đèn
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinhHoc(HoSo.class, "LOAI"));
				dua(p, sinh.above());
			}
			CU.forEach((q, st) -> w.setBlock(q, st, 18));
			CU.clear();
			lenhMc(s, "player " + TEN + " kill");
		});
		doi("nguoi gia roi di", 200, () -> a.get() == null);
		cho(40); // đợi luồng đĩa ghi xong vào thư mục tạm
		lam(() -> {
			if (id[0] != null) ((Map<?, ?>) tinhHoc(HoSo.class, "BANG")).remove(id[0]);
			if (s.getPlayerList().getPlayerByName(TEN + "B") != null) lenhMc(s, "player " + TEN + "B kill");
			try (var ds = Files.walk(tam[0])) {
				for (Path t : ds.sorted(Comparator.reverseOrder()).toList()) Files.delete(t);
			} catch (IOException e) {
				kiem("don thu muc tam", false, e);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}
}
