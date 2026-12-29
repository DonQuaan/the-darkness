package dqcuudao;

import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm huyệt và sức của Cửu Đạo, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cuudao-suc, kết quả ở log, dòng [Thu]. */
final class TuKiemCuuDaoSuc {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "ThuDaoSuc";
	private static final List<String> KHOA = List.of("cuudao", "cuudao.suc", "cuudao.kiep", "cuudao.chany");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	/** Một thay đổi thuộc tính mà huyệt phải tạo ra. */
	private record Doi(Holder<Attribute> thuocTinh, double so, boolean phanTram) {}

	private TuKiemCuuDaoSuc() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cuudao-suc")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cuudao-suc: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	/** Hồ sơ dạng chữ, bỏ số phút chơi vì đồng hồ tự cộng. */
	private static String hoSo(ServerPlayer p) throws Exception {
		Object c = ((AttachmentTarget) p).getAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
		if (c == null) return "";
		CompoundTag t = ((CompoundTag) c).copy();
		t.remove("phut");
		return t.toString();
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a - b) < 1e-6;
	}

	private static double gt(LivingEntity e, Holder<Attribute> a) {
		return e.getAttributeValue(a);
	}

	/** Số modifier của Cửu Đạo đang gắn trên một sinh vật. */
	private static int soModifier(LivingEntity e) {
		return (int) BuiltInRegistries.ATTRIBUTE.listElements().mapToLong(h -> {
			AttributeInstance a = e.getAttribute(h);
			return a == null ? 0 : a.getModifiers().stream().map(AttributeModifier::id)
				.filter(id -> id.getNamespace().equals("the-darkness") && id.getPath().startsWith("cuudao/")).count();
		}).sum();
	}

	private static void canh(ServerPlayer p, int so) {
		HoSo.ghiSo(p, "cuudao.canh", so);
		SucDao.soat(p);
	}

	private static void diemMoiDao(ServerPlayer p, double diem) {
		for (Dao d : Dao.values()) TuVi.dat(p, d, diem);
	}

	private static void dongHet(ServerPlayer p) {
		HoSo.ghiSo(p, Huyet.KHOA, 0);
		Huyet.xoa();
		SucDao.soat(p);
	}

	/** Máu mất khi nhận một đòn 4 điểm, đo từ máu đầy. */
	private static double matMau(ServerLevel w, LivingEntity e, net.minecraft.world.damagesource.DamageSource nguon) throws Exception {
		e.setHealth(e.getMaxHealth());
		e.damageCooldownTime = 0;
		float truoc = e.getHealth();
		e.hurtServer(w, nguon, 4);
		double mat = truoc - e.getHealth();
		e.setHealth(e.getMaxHealth());
		return mat;
	}

	private static Mob tha(ServerLevel w, Mob e, BlockPos o) {
		e.setPos(o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5);
		e.setNoAi(true);
		e.setPersistenceRequired();
		w.addFreshEntity(e);
		return e;
	}

	private static List<Doi> mongDoi(Dao d, int thu) {
		return switch (d.ma + thu) {
			case "khaison1", "khaison3" -> List.of(new Doi(Attributes.BLOCK_BREAK_SPEED, 0.04, true));
			case "khaison2" -> List.of(new Doi(Attributes.SUBMERGED_MINING_SPEED, 0.2, false));
			case "satphat1" -> List.of(new Doi(Attributes.KNOCKBACK_RESISTANCE, 0.1, false));
			case "viendu1" -> List.of(new Doi(Attributes.SAFE_FALL_DISTANCE, 2, false));
			case "viendu2" -> List.of(new Doi(Attributes.MOVEMENT_SPEED, 0.03, true));
			case "viendu3" -> List.of(new Doi(Attributes.STEP_HEIGHT, 0.4, false));
			case "kientao1", "kientao3" -> List.of(new Doi(Attributes.BLOCK_INTERACTION_RANGE, 0.5, false));
			case "kientao2" -> List.of(new Doi(Attributes.SNEAKING_SPEED, 0.15, false));
			case "dienvien2" -> List.of(new Doi(Attributes.MOVEMENT_EFFICIENCY, 0.3, false));
			case "dienvien3", "phukhi2" -> List.of(new Doi(Attributes.LUCK, 0.5, false));
			case "hoathuc3" -> List.of(new Doi(Attributes.BURNING_TIME, -0.2, true));
			case "nguan1" -> List.of(new Doi(Attributes.OXYGEN_BONUS, 1, false));
			case "nguan2" -> List.of(new Doi(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.2, false));
			case "nguan3" -> List.of(new Doi(Attributes.LUCK, 1, false));
			default -> List.of();
		};
	}

	/** Huyệt không phải thuộc tính: trả số đo mà huyệt làm đổi. */
	private static double doKhac(ServerPlayer p, LivingEntity bo, Dao d, int thu) {
		return switch (d.ma + thu) {
			case "dienvien1", "hoathuc1", "phukhi1", "nguthu3" -> TuVi.nguong(p, d, "thu");
			case "satphat2", "satphat3" -> HeSoMoi.gay(p, bo);
			case "phukhi3" -> {
				DoTuoi.xoaHet();
				yield TuVi.cong(p, d, "thu", 4, true);
			}
			// đo riêng: hoathuc2 ở lửa trại, nguthu1 và nguthu2 trên ngựa
			case "hoathuc2", "nguthu1", "nguthu2" -> 0;
			default -> {
				if (mongDoi(d, thu).isEmpty()) throw new IllegalStateException("huyet chua co phep do: " + d.ma + thu);
				yield 0;
			}
		};
	}

	private static boolean dungKhac(Dao d, int thu, double truoc, double sau) {
		return switch (d.ma + thu) {
			case "dienvien1", "hoathuc1", "phukhi1", "nguthu3" -> gan(sau, truoc * 1.5);
			case "satphat2", "satphat3" -> gan(sau - truoc, 0.01);
			case "phukhi3" -> gan(truoc, 4) && gan(sau, 5);
			default -> gan(sau, truoc);
		};
	}

	/** Mở rồi đóng cả 27 huyệt, mỗi lần một cái. Trả tên các huyệt sai. */
	private static List<String> thuTungHuyet(ServerPlayer p, LivingEntity bo, long[] nhip) {
		List<String> sai = new ArrayList<>();
		for (Dao d : Dao.values()) {
			for (int thu = 1; thu <= 3; thu++) {
				List<Doi> doi = mongDoi(d, thu);
				double[] cu = doi.stream().mapToDouble(x -> gt(p, x.thuocTinh())).toArray();
				int soCu = soModifier(p);
				double khacCu = doKhac(p, bo, d, thu);
				String mo = Huyet.bam(p, d, thu);
				boolean ok = mo == null && Huyet.mo(p, d, thu) && soModifier(p) == soCu + doi.size();
				for (int i = 0; i < doi.size(); i++) {
					Doi x = doi.get(i);
					double them = x.phanTram() ? p.getAttribute(x.thuocTinh()).getBaseValue() * x.so() : x.so();
					ok &= gan(gt(p, x.thuocTinh()) - cu[i], them);
				}
				ok &= dungKhac(d, thu, khacCu, doKhac(p, bo, d, thu));
				ok &= Huyet.bam(p, d, thu) == null && !Huyet.mo(p, d, thu) && soModifier(p) == soCu;
				for (int i = 0; i < doi.size(); i++) ok &= gan(gt(p, doi.get(i).thuocTinh()), cu[i]);
				nhip[0] += 1200;
				diemMoiDao(p, 4000);
				if (!ok) sai.add(d.ma + thu);
			}
		}
		return sai;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		ServerLevel am = s.getLevel(Level.NETHER);
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 40, 200, sinh.getZ() + 8);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		Mob[] thu = new Mob[2];
		long[] nhip = {0};
		double[] so = new double[4];
		String[] luu = new String[1];
		var spawn = "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival";

		DON.add(buoc(() -> {
			TuVi.batKipThu = null;
			DqCuuDao.heSoThu = 1;
			w.setBlock(san.offset(-1, 1, 1), Blocks.AIR.defaultBlockState(), 18);
			Huyet.nhipThu = null;
			Huyet.xoa();
			SucDao.chanY = ChanY::gay;
			DoTuoi.xoaHet();
			DungMay.dat(Set.of(), Set.of());
			CongTac.dat("cuudao", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
			CongTac.dat("cuudao", cu[0]);
			for (Mob m : thu) if (m != null) m.discard();
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			roiThu(p);
			SucDao.go(p);
			TreoMay.ep(id[0], null);
			TuVi.quen(id[0]);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			TuKiemCuuDaoNen.xoaThongKe(p);
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id[0] + ".json"));
			}
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
				w.setBlock(san.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 18);
				am.setBlock(san.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 18);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("cuudao");
			CongTac.dat("cuudao", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			for (String k : KHOA) CongTac.dat(k, true);
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) w.setBlock(san.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			lenhMc(s, spawn);
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		cho(110); // qua thời gian bất tử lúc mới vào và đồ phát lúc vào
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			TreoMay.ep(id[0], false);
			DungMay.dat(Set.of(), Set.of());
			p.setGameMode(GameType.SURVIVAL);
			SucDao.chanY = q -> 0;
			Huyet.nhipThu = () -> nhip[0];
			TuVi.batKipThu = 1.0;
			TuKiemCuuDaoNen.xoaThongKe(p);
			TuVi.khaiMo(p);
			diemMoiDao(p, 0);
			dongHet(p);
			canh(p, 0);
			thu[0] = tha(w, EntityTypes.COW.create(w, EntitySpawnReason.COMMAND), san.offset(2, 0, 2));
			// ngựa thả sớm: mod khác chỉnh chỉ số ở những nhịp đầu, số gốc phải đo sau đó
			thu[1] = tha(w, EntityTypes.HORSE.create(w, EntitySpawnReason.COMMAND), san.offset(-2, 0, -2));
		});
		cho(30);
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob bo = thu[0];
			so[0] = p.getMaxHealth();
			kiem("pham: khong modifier nao", soModifier(p) == 0, soModifier(p));
			double giap = gt(p, Attributes.ARMOR), ben = gt(p, Attributes.ARMOR_TOUGHNESS), chiu = HeSoMoi.chiu(p);
			double nhan = matMau(w, p, w.damageSources().cactus());

			canh(p, 2);
			double truc = p.getMaxHealth();
			canh(p, 3);
			for (int i = 0; i < 20; i++) SucDao.soat(p);
			kiem("tim: truc co +2, kim dan +4, soat 20 lan khong hon", truc == so[0] + 2 && p.getMaxHealth() == so[0] + 4 && soModifier(p) == 1,
				so[0] + " " + truc + " " + p.getMaxHealth());
			double nhanSau = matMau(w, p, w.damageSources().cactus());
			kiem("kim dan khong doi giap, do ben giap, sat thuong nhan", gt(p, Attributes.ARMOR) == giap && gt(p, Attributes.ARMOR_TOUGHNESS) == ben
				&& HeSoMoi.chiu(p) == chiu && nhan > 0 && gan(nhan, nhanSau), nhan + " " + nhanSau);

			TuVi.dat(p, Dao.SATPHAT, 4000);
			String hai = Huyet.bam(p, Dao.SATPHAT, 2), ba = Huyet.bam(p, Dao.SATPHAT, 3);
			SucDao.chanY = q -> 0.02;
			double bat = HeSoMoi.gay(p, bo);
			CongTac.dat("cuudao.suc", false);
			double tat = HeSoMoi.gay(p, bo);
			CongTac.dat("cuudao.suc", true);
			SucDao.chanY = q -> 0.2;
			double kep = HeSoMoi.gay(p, bo);
			SucDao.chanY = q -> 0.02;
			kiem("sat thuong: dong gop 0.06, kep 0.08", hai == null && ba == null && gan(bat - tat, 0.06) && gan(kep - tat, 0.08), (bat - tat) + " " + (kep - tat));

			CongTac.dat("cuudao.suc", false);
			double a = matMau(w, bo, w.damageSources().playerAttack(p));
			CongTac.dat("cuudao.suc", true);
			double b = matMau(w, bo, w.damageSources().playerAttack(p));
			double heSo = (1 + bat) / (1 + tat);
			kiem("danh bo: mau mat chenh dung he so", a > 0 && Math.abs(b / a - heSo) <= 0.01 * heSo, a + " " + b + " " + heSo);
			SucDao.chanY = q -> 0;

			dongHet(p);
			canh(p, 1);
			TuVi.dat(p, Dao.KHAISON, 160);
			String cap4 = Huyet.bam(p, Dao.KHAISON, 1);
			TuVi.dat(p, Dao.KHAISON, 4000);
			String m1 = Huyet.bam(p, Dao.KHAISON, 1), m2 = Huyet.bam(p, Dao.KHAISON, 2), m3 = Huyet.bam(p, Dao.KHAISON, 3);
			String dong = Huyet.bam(p, Dao.KHAISON, 1), som = Huyet.bam(p, Dao.KHAISON, 3);
			nhip[0] += 1200;
			String muon = Huyet.bam(p, Dao.KHAISON, 3);
			kiem("cap 4 tu choi; het 2 o tu choi; dong, cho 60 giay, mo cai khac duoc", cap4 != null && m1 == null && m2 == null && m3 != null
				&& dong == null && som != null && muon == null, cap4 + " | " + m3 + " | " + som);
			long mat = HoSo.docSo(p, Huyet.KHOA);
			TuVi.dat(p, Dao.KHAISON, 0);
			SucDao.soat(p);
			boolean ngung = !Huyet.mo(p, Dao.KHAISON, 2) && soModifier(p) == 0 && HoSo.docSo(p, Huyet.KHOA) == mat;
			TuVi.dat(p, Dao.KHAISON, 4000);
			SucDao.soat(p);
			kiem("cap tut thi huyet ngung, bit duoc giu", ngung && Huyet.mo(p, Dao.KHAISON, 2) && soModifier(p) == 2, mat + " " + soModifier(p));

			dongHet(p);
			diemMoiDao(p, 4000);
			canh(p, 3);
			List<String> sai = thuTungHuyet(p, bo, nhip);
			kiem("27 huyet: mo doi dung so, dong ve cu", sai.isEmpty(), sai);

			dongHet(p);
			Mob ngua = thu[1];
			so[1] = gt(ngua, Attributes.MOVEMENT_SPEED);
			so[2] = gt(ngua, Attributes.JUMP_STRENGTH);
			so[3] = gt(ngua, Attributes.SAFE_FALL_DISTANCE);
			String n1 = Huyet.bam(p, Dao.NGUTHU, 1), n2 = Huyet.bam(p, Dao.NGUTHU, 2);
			boolean len = p.startRiding(ngua, true, false);
			kiem("mo huyet ngu thu va len ngua", n1 == null && n2 == null && len, n1 + " " + n2 + " " + len);
		});
		BooleanSupplier nguaTang = () -> {
			Mob n = thu[1];
			return gan(gt(n, Attributes.MOVEMENT_SPEED), so[1] * 1.08)
				&& gan(gt(n, Attributes.JUMP_STRENGTH), so[2] * 1.1)
				&& gan(gt(n, Attributes.SAFE_FALL_DISTANCE), so[3] + 3);
		};
		BooleanSupplier nguaCu = () -> gt(thu[1], Attributes.MOVEMENT_SPEED) == so[1] && gt(thu[1], Attributes.JUMP_STRENGTH) == so[2]
			&& gt(thu[1], Attributes.SAFE_FALL_DISTANCE) == so[3] && soModifier(thu[1]) == 0;
		cho(25);
		lam(() -> {
			kiem("cuoi ngua: toc do, nhay, roi an toan tang", nguaTang.getAsBoolean(), soModifier(thu[1]) + " " + gt(thu[1], Attributes.MOVEMENT_SPEED) + "/" + so[1] + " "
				+ gt(thu[1], Attributes.JUMP_STRENGTH) + "/" + so[2] + " " + gt(thu[1], Attributes.SAFE_FALL_DISTANCE) + "/" + so[3]);
			ai.get().stopRiding();
		});
		cho(21);
		lam(() -> {
			kiem("xuong ngua: ve cu trong 1 giay", nguaCu.getAsBoolean(), soModifier(thu[1]));
			ai.get().startRiding(thu[1], true, false);
		});
		cho(25);
		lam(() -> {
			boolean tang = nguaTang.getAsBoolean();
			luu[0] = String.valueOf(tang);
			lenhMc(s, "player " + TEN + " kill");
		});
		VIEC.add(doi("nguoi cuoi thoat", 200, () -> ai.get() == null));
		lam(() -> {
			kiem("nguoi cuoi thoat thi ngua ve cu", luu[0].equals("true") && nguaCu.getAsBoolean(), luu[0] + " " + soModifier(thu[1]));
			lenhMc(s, spawn);
		});
		VIEC.add(doi("nguoi gia vao lai", 400, () -> ai.get() != null));
		cho(110);
		lam(() -> {
			ServerPlayer p = ai.get();
			TreoMay.ep(id[0], false);
			roiThu(p);
			thu[1].discard();
			dongHet(p);
			Huyet.bam(p, Dao.KHAISON, 1);
			Huyet.bam(p, Dao.SATPHAT, 2);
			Huyet.bam(p, Dao.VIENDU, 2);
		});
		cho(30);
		lam(() -> {
			ServerPlayer p = ai.get();
			so[1] = soModifier(p);
			so[2] = p.getMaxHealth();
			so[3] = HeSoMoi.gay(p, thu[0]);
			luu[0] = hoSo(p);
			CongTac.dat("cuudao.suc", false);
		});
		cho(21);
		lam(() -> {
			ServerPlayer p = ai.get();
			double tat = HeSoMoi.gay(p, thu[0]);
			SucDao.go(p); // gỡ nguồn để lấy số nền không có Cửu Đạo
			double nen = HeSoMoi.gay(p, thu[0]);
			kiem("tat cuudao.suc: trong 1 giay het modifier, sat thuong 0, ho so khong doi", so[1] == 3 && soModifier(p) == 0
				&& p.getMaxHealth() == so[0] && tat == nen && hoSo(p).equals(luu[0]), so[1] + " " + soModifier(p) + " " + (tat - nen));
			CongTac.dat("cuudao.suc", true);
		});
		cho(25);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("bat lai thi tro ve", soModifier(p) == so[1] && p.getMaxHealth() == so[2] && gan(HeSoMoi.gay(p, thu[0]), so[3]),
				soModifier(p) + " " + p.getMaxHealth() + " " + HeSoMoi.gay(p, thu[0]));
			CongTac.dat("cuudao", false);
		});
		cho(25);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("tat ca he: het modifier, mau khong vuot toi da", soModifier(p) == 0 && p.getMaxHealth() == so[0] && p.getHealth() <= p.getMaxHealth(),
				soModifier(p) + " " + p.getHealth());
			for (String k : KHOA) CongTac.dat(k, true);
		});
		cho(45);
		// «kill <tên>» lên người giả Carpet chỉ ngắt kết nối, không đi qua cái chết: phải gây sát thương thật.
		int[] soChet = new int[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			soChet[0] = p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS));
			lenhMc(s, "damage " + TEN + " 100000 minecraft:out_of_world");
		});
		VIEC.add(doi("nguoi gia chet", 200, () -> ai.get() == null));
		cho(20);
		lam(() -> lenhMc(s, spawn));
		VIEC.add(doi("nguoi gia hoi sinh", 400, () -> ai.get() != null));
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			TreoMay.ep(id[0], false);
			int chet = p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS)) - soChet[0];
			kiem("chet va hoi sinh: co lai trong 2 giay, khong nhan doi", chet == 1 && soModifier(p) == so[1] && p.getMaxHealth() == so[2],
				soModifier(p) + " " + p.getMaxHealth() + ", so lan chet +" + chet);
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) am.setBlock(san.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			lenhMc(s, "execute in minecraft:the_nether run tp " + TEN + " " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5));
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			boolean qua = p.level().dimension() == Level.NETHER;
			kiem("sang Nether: con du, khong nhan doi", qua && soModifier(p) == so[1] && p.getMaxHealth() == so[2], qua + " " + soModifier(p));
			lenhMc(s, "execute in minecraft:overworld run tp " + TEN + " " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5));
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			boolean ve = p.level().dimension() == Level.OVERWORLD;
			kiem("ve Overworld: con du, khong nhan doi", ve && soModifier(p) == so[1] && p.getMaxHealth() == so[2], ve + " " + soModifier(p));
		});
		// ---- lửa trại: chạy đúng một phút thật của hệ ----
		BlockPos lua = san.offset(-1, 1, 1);
		lam(() -> {
			ServerPlayer p = ai.get();
			dongHet(p);
			canh(p, 1);
			diemMoiDao(p, 4000);
			w.setBlock(lua, Blocks.CAMPFIRE.defaultBlockState(), 18);
			DoTuoi.xoaHet();
			DoTuoi.met(id[0], Dao.KHAISON, "thu", 100);
			DqCuuDao.heSoThu = 60;
		});
		cho(20);
		lam(() -> {
			ServerPlayer p = ai.get();
			DqCuuDao.heSoThu = 1;
			so[0] = DoTuoi.doMet(id[0], Dao.KHAISON, "thu");
			kiem("lua trai: moi phut giam 25 ke ca loai dang lam", so[0] == 75, so[0]);
			Huyet.xoa();
			String mo = Huyet.bam(p, Dao.HOATHUC, 2);
			kiem("mo huyet lua trai", mo == null, mo);
			DoTuoi.xoaHet();
			DoTuoi.met(id[0], Dao.KHAISON, "thu", 100);
			DqCuuDao.heSoThu = 60;
		});
		cho(20);
		lam(() -> {
			DqCuuDao.heSoThu = 1;
			double met = DoTuoi.doMet(id[0], Dao.KHAISON, "thu");
			kiem("huyet hoathuc2: lua trai giam 40", met == 60, met);
			w.setBlock(lua, Blocks.AIR.defaultBlockState(), 18);
		});

		// ---- hồ sơ bị thay bằng bản chưa khai mở ----
		lam(() -> {
			ServerPlayer p = ai.get();
			dongHet(p);
			canh(p, 0);
			so[0] = p.getMaxHealth();
			canh(p, 3);
			Huyet.bam(p, Dao.KHAISON, 1);
			so[1] = HoSo.docSo(p, TuVi.KHOA_MO);
			TuVi.dat(p, Dao.SATPHAT, 4000);
			Huyet.bam(p, Dao.SATPHAT, 2);
			SucDao.soat(p);
			CongTac.dat("cuudao.suc", false);
			so[3] = HeSoMoi.gay(p, thu[0]);
			CongTac.dat("cuudao.suc", true);
			so[2] = HeSoMoi.gay(p, thu[0]) - so[3];
			kiem("truoc khi nhap de: co tim va modifier", p.getMaxHealth() == so[0] + 4 && soModifier(p) >= 2, p.getMaxHealth() + " " + soModifier(p));
			HoSo.ghiSo(p, TuVi.KHOA_MO, 0);
		});
		cho(25);
		lam(() -> {
			ServerPlayer p = ai.get();
			double gay = HeSoMoi.gay(p, thu[0]);
			kiem("ho so thanh chua khai mo: go tim, modifier va sat thuong", so[2] > 0 && gan(gay, so[3]) && p.getMaxHealth() == so[0] && soModifier(p) == 0,
				so[2] + " " + (gay - so[3]) + " " + p.getMaxHealth() + " " + soModifier(p));
			HoSo.ghiSo(p, TuVi.KHOA_MO, (long) so[1]);
		});
		lam(TuKiemCuuDaoSuc::sangDon);
	}

	/** Người vào lại có thể còn ngồi trên con ngựa lưu cùng mình: xuống và bỏ nó. */
	private static void roiThu(ServerPlayer p) {
		var thu = p.getVehicle();
		if (thu == null) return;
		p.stopRiding();
		thu.discard();
	}
}
