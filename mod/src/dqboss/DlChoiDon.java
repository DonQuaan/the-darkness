package dqboss;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.LopDon;
import dq2nen.Moc;
import dq2nen.Nhip2;
import dq2nen.loi.LuatDon;
import dqchung.SoDo;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * Trận boss trong thế giới chơi đơn (server tích hợp ở máy người chơi, kể cả khi mở cho bạn cùng mạng). Entrypoint "server" không chạy ở đó
 * nên lớp này nối giúp. Công tắc "boss_don" mặc định tắt: tắt thì không gọi được trận mới, trận đang đánh và phần thưởng còn nợ vẫn giữ.
 */
final class DlChoiDon implements Goi2 {
	static final String KHOA = "boss_don";

	/** Các trường tĩnh thuộc về một thế giới. Server riêng tắt là hết chương trình; ở máy người chơi thì còn nguyên khi mở thế giới sau. */
	record ONho(Class<?> lop, List<String> truong) {}

	static final List<ONho> THEO_THE_GIOI = List.of(
		// "tat" cố ý để nguyên: đã đóng sổ thì mọi lệnh ghi phải im cho tới khi SoTran.mo mở sổ mới
		new ONho(SoTran.class, List.of("dang", "song", "cho", "huy", "boSau", "dangGo", "no", "daHa", "quaCuoi", "chon", "hoan", "soChon", "treo", "may", "lanTuNhien", "phatSach", "tep")),
		new ONho(NghiThuc.class, List.of("hoi", "hen", "vuaCham")),
		new ONho(TuNhien.class, List.of("sap", "con")),
		new ONho(Tran.class, List.of("THUA")),
		new ONho(VatCham.class, List.of("DANG", "VUA")),
		new ONho(SucBen.class, List.of("cheToi")), // mốc tick: thế giới sau đếm lại từ 0
		new ONho(DqBoss.class, List.of("ton", "nang")),
		new ONho(SoDo.class, List.of("CHO"))); // chơi đơn không mở sổ đo: dòng "monquy" của mỗi lần nhận quà boss xếp hàng mà không ai xả

	/** Chạy cả trên server riêng, nơi entrypoint "server" đã lo: không làm gì ở đây. */
	@Override
	public void dangKy() {}

	/** Sau mọi entrypoint main, đúng chỗ mà server riêng gọi DqBoss: công tắc mở trước, boss dữ liệu đã vào danh sách. */
	@Override
	public void phiaNguoiChoi() {
		if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) noi();
	}

	static void noi() {
		if (!DqBoss.dangKy(true, () -> Bat.co(KHOA))) return;
		// server riêng làm hai việc dưới bằng PlayerListMixin, mà mixin đó chỉ nạp ở server riêng
		ServerPlayerEvents.LEAVE.register(p -> SoTran.chot(p.getUUID())); // game ghi túi người này ngay sau đây
		Moc.HOI_SINH.add(DqBoss::hoiSinh);
		// Lì Đòn và đánh một mình: server riêng nhân ở quantri.SatThuong, mà mixin gọi nó cũng chỉ nạp ở server riêng.
		// Không xếp ở bậc CO_CHE: LuatDon ép tích của bậc ấy vào sàn 0,70 nên từ lần chết thứ ba đòn hết nhẹ đi.
		LopDon.them("boss_don.suc", LuatDon.KHE, d -> d.nguoiDanh() ? 1 : SucBen.heSo(d.nguoi(), d.nguon()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> donSach());
		// công tắc mặc định tắt nên lần bật đầu tiên luôn ở giữa buổi chơi, lúc việc tặng sổ khi vào thế giới đã qua
		Nhip2.moiNguoi(100, p -> {
			if (Bat.co(KHOA) && p.isAlive()) SachBoss.phatLanDau(p);
		});
	}

	/**
	 * Công tắc tắt thì "/boss" và "/boss goi" chỉ nói cách bật. Quyền của lệnh không được hỏi công tắc, nên ở đây đăng ký đè phần chạy lên các nút
	 * SachBoss vừa dựng; quyền của nút cũ giữ nguyên.
	 */
	static void gacLenh(CommandDispatcher<CommandSourceStack> d) {
		var cu = d.getRoot().getChild("boss");
		var moi = Commands.literal("boss").executes(gac(cu.getCommand()));
		var goi = Commands.literal("goi");
		for (var x : cu.getChild("goi").getChildren()) goi.then(Commands.literal(x.getName()).executes(gac(x.getCommand())));
		d.register(moi.then(goi));
	}

	private static Command<CommandSourceStack> gac(Command<CommandSourceStack> cu) {
		return c -> {
			if (Bat.co(KHOA)) return cu.run(c);
			c.getSource().sendFailure(Component.literal("Trận boss ở chơi đơn đang tắt. Ai có quyền dùng lệnh thì gõ /congtac " + KHOA + " bat."));
			return 0;
		};
	}

	/** Quên sạch thế giới vừa đóng. Không đụng tới tệp sổ. */
	static void donSach() {
		for (ONho o : THEO_THE_GIOI) for (String ten : o.truong()) {
			try {
				Field f = o.lop().getDeclaredField(ten);
				f.setAccessible(true);
				don(f);
			} catch (ReflectiveOperationException | RuntimeException e) {
				DqBoss.LOG.error("[Boss] khong don duoc {}.{}", o.lop().getSimpleName(), ten, e);
			}
		}
	}

	/** Bảng, danh sách thì làm rỗng tại chỗ; còn lại đưa về giá trị lúc mới nạp lớp. */
	static void don(Field f) throws IllegalAccessException {
		Object v = f.get(null);
		if (v instanceof Map<?, ?> m) m.clear();
		else if (v instanceof Collection<?> c) c.clear();
		else if (f.getType() == boolean.class) f.setBoolean(null, false);
		else if (f.getType() == int.class) f.setInt(null, 0);
		else if (f.getType() == long.class) f.setLong(null, 0);
		else if (!f.getType().isPrimitive()) f.set(null, null);
		else throw new IllegalArgumentException("kieu chua biet don: " + f.getType());
	}
}
