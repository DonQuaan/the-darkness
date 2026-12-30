package dqboss;

import chung.Kiem;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Moc;
import dq2nen.Nhip2;
import dqchung.CongTac;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** Chơi đơn: nối sự kiện đúng một lần, đóng thế giới thì mọi trường tĩnh giữ trạng thái về rỗng. */
public class ThuChoiDon {
	/** Trường tĩnh đổi được nhưng không thuộc về thế giới nào, kèm lý do được giữ qua nhiều thế giới. */
	private static final Map<String, String> GIU = Map.ofEntries(
		Map.entry("SoTran.tat", "đã đóng sổ thì im tới lần mở sau"),
		Map.entry("SucBen.raid", "mod raid cắm vào lúc khởi động"),
		Map.entry("DqBoss.choGoi", "chọn một lần lúc nối"),
		Map.entry("DqBoss.daDangKy", "chặn nối hai lần"),
		Map.entry("VatCham.daNghe", "chặn nối hai lần"),
		Map.entry("DiaDiem.tuNhien", "danh sách loại khối của game"),
		Map.entry("LoaiBoss.GOC", "danh sách boss"),
		Map.entry("LoaiBoss.THEM", "danh sách boss"),
		Map.entry("LoiMoi.PHU", "lời thoại"),
		Map.entry("LoiMoi.KHO", "lời thoại đã xếp"),
		Map.entry("SachBoss.TEN", "tên món"),
		Map.entry("Tran.CAP_QUAI", "bảng tên phần cộng theo cấp quái của mod khác, không đổi lúc chạy"),
		Map.entry("PhanThuong.quaRaid", "chỉ bật trong một lần chia quà, luôn tắt lại trong finally"),
		Map.entry("RaidApi.khoRaid", "mod raid cắm vào lúc khởi động"));

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	/** Mọi lớp dqboss sẵn có. Bỏ bộ tự kiểm trong game (chơi đơn không nối) và phần thuộc các gói 2.0 khác, tự dọn theo luật riêng. */
	private static List<Class<?>> cacLop() throws Exception {
		Set<String> ten = new TreeSet<>();
		var ds = ThuChoiDon.class.getClassLoader().getResources("dqboss");
		while (ds.hasMoreElements()) {
			URI u = ds.nextElement().toURI();
			if (!"file".equals(u.getScheme())) continue;
			for (File f : new File(u).listFiles()) if (f.getName().endsWith(".class")) ten.add(f.getName().replace(".class", ""));
		}
		List<Class<?>> ra = new ArrayList<>();
		for (String t : ten) if (!t.matches("(Thu|(Dl|Md|Cp|Ls)[A-Z]).*")) ra.add(Class.forName("dqboss." + t, false, ThuChoiDon.class.getClassLoader()));
		return ra;
	}

	private static boolean doiDuoc(Field f) {
		return Modifier.isStatic(f.getModifiers()) && !f.isSynthetic() && !f.isEnumConstant()
			&& (!Modifier.isFinal(f.getModifiers()) || Map.class.isAssignableFrom(f.getType()) || Collection.class.isAssignableFrom(f.getType()));
	}

	/** Đổ vào một giá trị khác rỗng, bằng đúng kiểu của trường. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void lamBan(Field f) throws Exception {
		Class<?> k = f.getType();
		if (Map.class.isAssignableFrom(k)) ((Map) f.get(null)).put(UUID.randomUUID(), "cu");
		else if (Collection.class.isAssignableFrom(k)) ((Collection) f.get(null)).add("cu");
		else if (k == boolean.class) f.setBoolean(null, true);
		else if (k == int.class) f.setInt(null, 777);
		else if (k == long.class) f.setLong(null, 777);
		else if (k == Path.class) f.set(null, Path.of("cu.json"));
		else f.set(null, vo(k == MinecraftServer.class ? Class.forName("net.minecraft.server.dedicated.DedicatedServer") : k));
	}

	/** Một đối tượng chưa chạy hàm tạo: mọi trường là 0 hoặc null. */
	private static Object vo(Class<?> k) throws Exception {
		Field u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		u.setAccessible(true);
		return ((sun.misc.Unsafe) u.get(null)).allocateInstance(k);
	}

	/** Nguồn lệnh không phải người chơi, đủ mọi quyền; chữ trả về dồn vào nghe. */
	private static CommandSourceStack nguon(StringBuilder nghe) {
		return new CommandSourceStack(new CommandSource() {
			@Override
			public void sendSystemMessage(Component c) {
				nghe.append(c.getString());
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
		}, Vec3.ZERO, Vec2.ZERO, null, PermissionSet.ALL_PERMISSIONS, Component.literal("thu"), null);
	}

	private static boolean rong(Field f) throws Exception {
		Object v = f.get(null);
		return switch (v) {
			case null -> true;
			case Map<?, ?> m -> m.isEmpty();
			case Collection<?> c -> c.isEmpty();
			case Boolean b -> !b;
			case Number n -> n.longValue() == 0;
			default -> false;
		};
	}

	/** Bao nhiêu hàm đang nghe ở mỗi sự kiện mà boss dùng. */
	private static List<Integer> soNghe() throws Exception {
		List<Integer> ra = new ArrayList<>();
		for (Object e : List.of(ServerLifecycleEvents.SERVER_STARTING, ServerLifecycleEvents.SERVER_STOPPING, ServerLifecycleEvents.SERVER_STOPPED, ServerLifecycleEvents.BEFORE_SAVE, ServerTickEvents.END_SERVER_TICK,
			ServerEntityEvents.ENTITY_LOAD, ServerEntityEvents.ENTITY_UNLOAD, ServerLivingEntityEvents.ALLOW_DAMAGE, ServerLivingEntityEvents.AFTER_DAMAGE, ServerLivingEntityEvents.ALLOW_DEATH, ServerLivingEntityEvents.AFTER_DEATH,
			UseBlockCallback.EVENT, AttackEntityCallback.EVENT, UseEntityCallback.EVENT, UseItemCallback.EVENT, ServerPlayConnectionEvents.JOIN, ServerPlayerEvents.LEAVE, CommandRegistrationCallback.EVENT)) {
			Class<?> k = e.getClass();
			while (!k.getSimpleName().equals("ArrayBackedEvent")) k = k.getSuperclass();
			Field f = truong(k, "handlers");
			ra.add(((Object[]) f.get(e)).length);
		}
		ra.add(Moc.HOI_SINH.size());
		ra.add(((List<?>) truong(Nhip2.class, "NGUOI").get(null)).size());
		return ra;
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();

		// --- Bảng dọn kể đủ mọi trường giữ trạng thái
		Set<String> don = new TreeSet<>();
		for (var o : DlChoiDon.THEO_THE_GIOI) if (o.lop().getPackageName().equals("dqboss")) for (String t : o.truong()) don.add(o.lop().getSimpleName() + "." + t);
		Set<String> co = new TreeSet<>(), sot = new TreeSet<>();
		int lop = 0;
		for (Class<?> c : cacLop()) {
			lop++;
			if (c == CauHinh.class) continue; // đọc lại từ tệp cấu hình của máy mỗi lần mở thế giới
			for (Field f : c.getDeclaredFields()) if (doiDuoc(f)) {
				String t = c.getSimpleName() + "." + f.getName();
				co.add(t);
				if (!don.contains(t) && !GIU.containsKey(t)) sot.add(t);
			}
		}
		Kiem.dung("thấy đủ các lớp của boss", lop > 40 && co.contains("SoTran.dang") && co.contains("Tran.THUA"), lop + " lớp, " + co.size() + " trường");
		Kiem.dung("không trường nào giữ trạng thái mà bảng dọn bỏ sót", sot.isEmpty(), sot);
		Kiem.dung("bảng dọn không kể trường đã đổi tên", co.containsAll(don), don.size() + " trường");
		Kiem.dung("danh sách giữ lại không kể trường đã đổi tên", co.containsAll(GIU.keySet()), GIU.size() + " trường");

		// --- Làm bẩn từng trường rồi dọn
		List<Field> ds = new ArrayList<>();
		for (var o : DlChoiDon.THEO_THE_GIOI) for (String t : o.truong()) ds.add(truong(o.lop(), t));
		Set<String> chuaBan = new TreeSet<>(), conBan = new TreeSet<>();
		for (Field f : ds) {
			lamBan(f);
			if (rong(f)) chuaBan.add(f.getName());
		}
		DlChoiDon.donSach();
		for (Field f : ds) if (!rong(f)) conBan.add(f.getName());
		Kiem.dung("trước khi dọn mọi trường đều có đồ", chuaBan.isEmpty(), chuaBan);
		Kiem.dung("dọn xong mọi trường đều rỗng", conBan.isEmpty(), conBan);
		DlChoiDon.donSach();
		Kiem.dung("dọn lần nữa lúc đã rỗng vẫn êm", rong(ds.getFirst()), "");

		// --- Hai thế giới nối nhau: sổ của thế giới trước không lọt sang thế giới sau
		Path cu = Path.of("the-gioi-cu.json").toAbsolutePath(), moi = Path.of("the-gioi-moi.json").toAbsolutePath();
		Files.deleteIfExists(moi);
		UUID ai = new UUID(1, 2);
		Files.writeString(cu, """
			{"lanTuNhien":5,"tran":[],"no":{"%1$s":[{"ma":"moc_tinh","dau":true}]},"daHa":{"moc_tinh":["%1$s"]},"phatSach":["%1$s"],"quaCuoi":{"moc_tinh":{"%1$s":3}},"soChon":4}
			""".formatted(ai));
		SoTran.doiSo(cu);
		Kiem.dung("thế giới cũ: đọc được sổ", BossApi.daHa("moc_tinh", ai) && SoTran.no.size() == 1 && SoTran.phatSach.contains(ai), SoTran.no.keySet());
		String truoc = Files.readString(cu);
		DlChoiDon.donSach();
		SoTran.luu();
		Kiem.dung("đóng rồi thì không ghi đè sổ rỗng lên sổ cũ", Files.readString(cu).equals(truoc), "");
		Kiem.dung("đóng rồi thì quên người của thế giới cũ", !BossApi.daHa("moc_tinh", ai) && SoTran.no.isEmpty() && SoTran.phatSach.isEmpty(), "");
		SoTran.doiSo(moi);
		Kiem.dung("thế giới mới: chưa ai hạ, chưa ai được phát sách", !BossApi.daHa("moc_tinh", ai) && !SoTran.phatSach.contains(ai), "");
		SoTran.doiSo(cu);
		Kiem.dung("mở lại thế giới cũ: còn nguyên", BossApi.daHa("moc_tinh", ai) && SoTran.no.size() == 1, "");

		// --- Nối đúng một lần, đóng thế giới là dọn
		List<Integer> khong = soNghe();
		DlChoiDon.noi();
		List<Integer> mot = soNghe();
		DlChoiDon.noi();
		new DqBoss().onInitializeServer();
		Kiem.dung("mỗi sự kiện đều có người nghe", !mot.contains(0), khong + " -> " + mot);
		Kiem.dung("gọi nối thêm hai lần không thêm người nghe", soNghe().equals(mot), soNghe());
		ServerLifecycleEvents.SERVER_STOPPED.invoker().onServerStopped(null);
		conBan.clear();
		for (Field f : ds) if (!rong(f)) conBan.add(f.getName());
		Kiem.dung("sự kiện đóng thế giới gọi hàm dọn", conBan.isEmpty(), conBan);

		// --- Tệp đăng ký và công tắc
		Kiem.moKho();
		var o = dq2nen.Kho2.mot("dangky", "boss-choi-don");
		Kiem.dung("lớp trong tệp đăng ký dựng được", o != null && Khoi2.dung(o.getAsJsonArray("lop").get(0).getAsString()) instanceof Goi2, o);
		Kiem.dung("chưa khai thì tắt", !Bat.co(DlChoiDon.KHOA), "");
		CongTac.khai(List.of(o.getAsJsonArray("khoa").get(0).getAsString()));
		Kiem.dung("khai rồi, chưa ai đặt thì vẫn tắt", CongTac.coKhoa(DlChoiDon.KHOA) && !Bat.co(DlChoiDon.KHOA), "");
		CongTac.dat(DlChoiDon.KHOA, true);
		Kiem.dung("bật được bằng /congtac", Bat.co(DlChoiDon.KHOA), "");

		// --- Lệnh /boss theo công tắc
		CommandDispatcher<CommandSourceStack> d = new CommandDispatcher<>();
		SachBoss.lenh(d);
		var boss = d.getRoot().getChild("boss");
		var goi = boss.getChild("goi");
		var quyen = goi.getRequirement();
		var danhSach = boss.getChild("danhsach").getCommand();
		int nhanh = boss.getChildren().size(), con = goi.getChildren().size();
		DlChoiDon.gacLenh(d);
		boss = d.getRoot().getChild("boss");
		Kiem.dung("gác lệnh không thêm nhánh, không mất quyền của /boss goi", boss.getChildren().size() == nhanh && boss.getChild("goi").getChildren().size() == con && con >= 12
			&& boss.getChild("goi").getRequirement() == quyen && boss.getChild("danhsach").getCommand() == danhSach, nhanh + " nhánh, " + con + " boss");
		StringBuilder nghe = new StringBuilder();
		CongTac.dat(DlChoiDon.KHOA, false);
		int ra = d.execute("boss goi moc_tinh", nguon(nghe));
		Kiem.dung("tắt thì /boss goi không gọi, có nói cách bật", ra == 0 && nghe.toString().contains("/congtac boss_don bat") && SoTran.dang.isEmpty(), nghe);
		nghe.setLength(0);
		Kiem.dung("tắt thì /boss không đưa sổ tay", d.execute("boss", nguon(nghe)) == 0 && nghe.toString().contains("/congtac boss_don bat"), nghe);
		CongTac.dat(DlChoiDon.KHOA, true);
		boolean toiHamCu = false;
		try {
			d.execute("boss", nguon(nghe));
		} catch (CommandSyntaxException e) { // hàm cũ đòi người chơi
			toiHamCu = true;
		}
		Kiem.dung("bật thì /boss chạy hàm cũ", toiHamCu, "");

		// --- Tắt công tắc giữa lúc đang đếm ngược
		@SuppressWarnings("unchecked")
		List<Object> hen = (List<Object>) truong(NghiThuc.class, "hen").get(null);
		hen.add(vo(Class.forName("dqboss.NghiThuc$Hen")));
		lamBan(truong(TuNhien.class, "sap"));
		CongTac.dat(DlChoiDon.KHOA, false);
		ServerTickEvents.END_SERVER_TICK.invoker().onEndTick((MinecraftServer) vo(Class.forName("net.minecraft.server.dedicated.DedicatedServer")));
		Kiem.dung("tắt giữa lúc đếm ngược thì nghi thức và boss tự ra đều thôi", NghiThuc.soHen() == 0 && !TuNhien.dangBao(), NghiThuc.soHen());
		Kiem.xong();
	}
}
