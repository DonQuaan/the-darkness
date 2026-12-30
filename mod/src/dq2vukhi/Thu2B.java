package dq2vukhi;

import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2vai.ChieuVai;
import dq2vai.DqVai;
import dq2vai.SoVai;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bài thử "mon-2" trên máy thử: dòng 15 tới 27 của bảng 3A trong can-thu-trong-game.md (chiêu trên món, chiêu trên công cụ, vai).
 * Mọi việc diễn ra trên một sàn đá dựng tạm giữa trời; phần dọn trả lại khối, công tắc, hồ sơ, thực thể kể cả khi bài đứt giữa chừng.
 */
final class Thu2B implements Goi2 {
	@Override
	public void dangKy() {
		BaiThu2.dang("mon-2", b -> new Luot(b).soan());
	}

	// ---------- phần tính ----------
	/** Số thỏi phải có khi tong món quặng rơi ra mà phần nung là phan: lệch quá một là đã xét sót hoặc xét hai lần. */
	static boolean dungPhan(int thoi, int tong, double phan) {
		return tong > 0 && Math.abs(thoi - tong * phan) <= 1;
	}

	static boolean trong(double v, double tu, double den) {
		return v >= tu && v <= den;
	}

	static String so(double v) {
		return String.valueOf(Math.round(v * 100) / 100.0);
	}

	private interface Viec {
		void chay() throws Exception;
	}

	/** Một loại cây để gặt: tổng quả và hạt còn lại sau khi trồng lại phải nằm trong khoảng game cho rơi trừ một hạt mỗi gốc. */
	private record Cay(String ten, String mon, BlockState chin, BlockState dat, int goc, Item qua, int quaTu, int quaDen, Item hat, int hatTu, int hatDen) {}

	/** Một lần chạy bài. */
	private static final class Luot {
		static final String TEN = "ThuMon2A", BAN = "ThuMon2B";
		/** Sàn: ngang -RONG..RONG, dọc TRUOC..SAU, tính từ goc. */
		static final int RONG = 9, TRUOC = -6, SAU = 18;
		private static final BlockState DA = Blocks.STONE.defaultBlockState(), TRONG = Blocks.AIR.defaultBlockState();

		final BaiThu2.Bai b;
		final MinecraftServer s;
		final ServerLevel w;
		final BlockPos goc;
		/** Dòng và khúc đang soạn; dòng đang chạy. Một dòng của bảng có nhiều khúc (mỗi vai, mỗi loại cây một khúc). */
		private int soanDong, soanKhuc, dong;
		/** Khúc (kèm số dòng) đã ném lỗi nên bỏ phần còn lại; các khúc khác của cùng dòng vẫn chạy. */
		private final Set<Integer> bo = new HashSet<>();
		private final Map<BlockPos, BlockState> cu = new LinkedHashMap<>();
		/** Ô của dòng khác còn dùng tới cuối bài (đèn tạm sống một phút), không trả giữa chừng. */
		private final Set<BlockPos> giu = new HashSet<>();
		private final List<Entity> vat = new ArrayList<>();
		/** Theo thứ tự đã bật: cha trước, con sau. */
		private final Map<String, Boolean> congTac = new LinkedHashMap<>();
		private final List<String> daRa = new ArrayList<>();
		private final NhacCho nhac = new NhacCho();
		private UUID soiId;

		Luot(BaiThu2.Bai b) {
			this.b = b;
			s = b.s;
			w = s.overworld();
			BlockPos sinh = w.getRespawnData().pos();
			goc = new BlockPos(sinh.getX() + 64, 200, sinh.getZ() + 64); // ngoài vùng bảo vệ quanh điểm sinh
		}

		// ---------- khung ----------
		void lam(Viec v) {
			int d = soanDong, k = khoaKhuc();
			b.lam(() -> chay(d, k, v));
		}

		private int khoaKhuc() {
			return soanKhuc * 100 + soanDong;
		}

		private void chay(int d, int k, Viec v) {
			if (bo.contains(k)) return;
			dong = d;
			try {
				v.chay();
			} catch (Exception | LinkageError e) {
				bo.add(k);
				Khoi2.LOG.error("[Thu] dong 3A-{} nem loi, bo phan con lai cua khuc nay", d, e);
				kiem("chay het khuc", false, e);
			}
		}

		/** Đợi tới khi đúng: quá hạn thì báo hỏng đúng bước ấy, bước sau vẫn chạy và tự báo số đo được. */
		void cho(String y, int han, BooleanSupplier dung) {
			doi(y, han, true, dung);
		}

		/** phaiDung false: chỉ để thời gian trôi, hết hạn là xong việc. Nhắc log đều để bộ chạy không tưởng bài đã dứt. */
		private void doi(String y, int han, boolean phaiDung, BooleanSupplier dung) {
			int d = soanDong, k = khoaKhuc();
			int[] n = {0};
			b.doi("3A-" + d + " " + y, han + 20, () -> {
				if (bo.contains(k)) return true;
				if (n[0]++ >= han) {
					if (phaiDung) b.kiem("3A-" + d + " " + y + " trong han", false, han + " tick");
					return true;
				}
				nhac.cho("3A-" + d + " " + y, n[0], han);
				boolean[] ra = {false};
				chay(d, k, () -> ra[0] = dung.getAsBoolean());
				return ra[0];
			});
		}

		void nghi(int tick) {
			doi("nghi", tick, false, () -> false);
		}

		/** Chạy v mỗi tick trong chừng ấy tick. */
		void moiTick(int tick, Runnable v) {
			doi("theo doi", tick, false, () -> {
				v.run();
				return false;
			});
		}

		void kiem(String y, boolean dung, Object thay) {
			b.kiem("3A-" + dong + " " + y, dung, thay);
		}

		static void ghiChu(int d, String y) {
			Khoi2.LOG.info("[Thu] GHI CHU 3A-{}: {}", d, y);
		}

		void boQua(String vi) {
			Khoi2.LOG.info("[Thu] BO QUA 3A-{}: {}", dong, vi);
		}

		void dongMoi(int d) {
			soanDong = d;
			soanKhuc++;
			lam(this::chuanBi);
			nghi(3);
		}

		// ---------- người, món, vật ----------
		ServerPlayer p() {
			return b.nguoi(TEN);
		}

		ServerPlayer ban() {
			return b.nguoi(BAN);
		}

		Vec3 cho(double dx, double dy, double dz) {
			return new Vec3(goc.getX() + 0.5 + dx, goc.getY() + 1 + dy, goc.getZ() + 0.5 + dz);
		}

		void dung(ServerPlayer q, double dx, double dy, double dz) {
			Vec3 c = cho(dx, dy, dz);
			q.setShiftKeyDown(false);
			q.stopUsingItem();
			q.teleportTo(c.x, c.y, c.z);
			q.setDeltaMovement(Vec3.ZERO);
			q.setYRot(0);
			q.setYHeadRot(0);
			q.setXRot(0);
			q.resetFallDistance();
		}

		void nhin(Vec3 c) {
			p().lookAt(EntityAnchorArgument.Anchor.EYES, c);
		}

		void khoe(ServerPlayer q) {
			if (Guc.dangGuc(q)) Guc.ep(q, false);
			q.removeAllEffects();
			q.clearFire();
			q.setAbsorptionAmount(0);
			q.setHealth(q.getMaxHealth());
			q.getFoodData().setFoodLevel(20);
			q.damageCooldownTime = 0;
		}

		/** Đầu mỗi dòng: sàn trống, người lành, tay không. */
		void chuanBi() {
			donVat();
			traSan();
			double dx = 0;
			for (ServerPlayer q : List.of(p(), ban())) {
				khoe(q);
				q.getInventory().clearContent();
				q.setNoGravity(false);
				dung(q, dx, 0, dx);
				dx -= 4;
			}
		}

		ItemStack cam(String ma) {
			ItemStack m = Noi.mon.tao(ma, 0, p().registryAccess());
			if (m.isEmpty()) throw new IllegalStateException("khong dung duoc mon " + ma);
			p().setItemInHand(InteractionHand.MAIN_HAND, m);
			return m;
		}

		/** Bấm chuột phải thật qua đường của game; true khi chiêu "ma" trên món ra được. Hồi của riêng chiêu ấy được xoá trước. */
		boolean bam(String ma) {
			ServerPlayer p = p();
			String k = ChayDong.khoaHoi(p.getUUID(), ma);
			int nay = Nhip2.tick();
			ChayDong.HOI.bot(k, nay, ChayDong.HOI.con(k, nay));
			p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
			p.stopUsingItem(); // giáo, khiên: chỉ xét chiêu, không xét động tác gốc của món
			return ChayDong.HOI.con(k, nay) > 0;
		}

		static double thamSo(String mon, String dong, String ten) {
			for (ChayDong.DongCam c : ChayDong.mon(mon).dong()) if (c.ma.equals(dong)) return c.p.so(ten);
			throw new IllegalStateException(mon + " khong co dong " + dong);
		}

		<T extends Mob> T con(EntityType<T> loai, double dx, double dz) {
			T m = loai.create(w, EntitySpawnReason.COMMAND);
			if (m == null) throw new IllegalStateException("khong sinh duoc " + loai);
			m.snapTo(cho(dx, 0, dz), 180, 0);
			m.setNoAi(true);
			m.setPersistenceRequired();
			if (!w.addFreshEntity(m)) throw new IllegalStateException("khong tha duoc " + loai);
			vat.add(m);
			for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.hang.")) m.removeTag(t);
			return m;
		}

		/** Con dẫn nhiều máu, không cháy nắng; tha: đẩy, kéo được nhưng không tự đi. */
		Mob dan(double dx, double dz, boolean tha) {
			Mob m = con(EntityTypes.HUSK, dx, dz);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
			m.setHealth(m.getMaxHealth());
			if (tha) {
				m.removeAllGoals(g -> true);
				m.setNoAi(false);
			}
			return m;
		}

		/** Đòn có chủ, đi trọn đường hurtServer của game. */
		void don(ServerPlayer q, double st, String loai, Entity ke) {
			q.damageCooldownTime = 0;
			b.lenh("damage " + q.getUUID() + " " + st + " minecraft:" + loai + " by " + ke.getUUID());
		}

		void banTen(LivingEntity ke, ServerPlayer dich) {
			Vec3 tu = ke.getEyePosition(), d = dich.position().add(0, 1.1, 0).subtract(tu);
			Arrow a = new Arrow(w, ke, new ItemStack(Items.ARROW), null);
			a.setPos(tu.add(d.normalize().scale(0.6)));
			a.shoot(d.x, d.y, d.z, 2, 0);
			w.addFreshEntity(a);
			vat.add(a);
		}

		AABB vungSan() {
			return new AABB(goc).inflate(RONG + 12, 20, SAU + 8);
		}

		int dem(Item mon) {
			int n = 0;
			for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, vungSan(), e -> e.getOwner() == null && e.getItem().is(mon))) n += e.getItem().getCount();
			return n + trongTui(mon);
		}

		int trongTui(Item mon) {
			int n = 0;
			for (int i = 0; i < p().getInventory().getContainerSize(); i++) if (p().getInventory().getItem(i).is(mon)) n += p().getInventory().getItem(i).getCount();
			return n;
		}

		// ---------- khối ----------
		BlockPos o(int dx, int dy, int dz) {
			return goc.offset(dx, dy, dz);
		}

		/** dy 0 là mặt sàn, 1 là ngang chân người. */
		BlockPos dat(int dx, int dy, int dz, BlockState st) {
			BlockPos o = o(dx, dy, dz);
			cu.putIfAbsent(o, w.getBlockState(o));
			w.setBlock(o, st, 18);
			return o;
		}

		void tuong(int x1, int x2, int cao, int z1, int z2) {
			for (int x = x1; x <= x2; x++) for (int y = 1; y <= cao; y++) for (int z = z1; z <= z2; z++) dat(x, y, z, DA);
		}

		void traSan() {
			cu.forEach((o, st) -> {
				BlockState ve = o.getY() == goc.getY() ? DA : st;
				if (!giu.contains(o) && !w.getBlockState(o).equals(ve)) w.setBlock(o, ve, 18);
			});
		}

		void donVat() {
			vat.forEach(Entity::discard);
			vat.clear();
			w.getEntitiesOfClass(Entity.class, vungSan(), e -> e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof Projectile).forEach(Entity::discard);
		}

		// ---------- phần riêng của vai ----------
		static Object goi(Class<?> lop, String ten, Class<?>[] kieu, Object... so) throws ReflectiveOperationException {
			Method m = lop.getDeclaredMethod(ten, kieu);
			m.setAccessible(true);
			return m.invoke(null, so);
		}

		static Object tinh(Class<?> lop, String ten) throws ReflectiveOperationException {
			Field f = lop.getDeclaredField(ten);
			f.setAccessible(true);
			return f.get(null);
		}

		static int soLoiVai() throws ReflectiveOperationException {
			int n = 0;
			for (Object v : ((Map<?, ?>) tinh(DqVai.class, "LOI")).values()) n += (Integer) v;
			return n;
		}

		void vach(double v) throws ReflectiveOperationException {
			goi(SoVai.class, "datVach", new Class<?>[] {ServerPlayer.class, double.class}, p(), v);
		}

		/** Ghi thẳng hồ sơ: đường /vai bắt đợi 30 giây không đánh nhau, bài "vai" đã thử đường ấy. Khung tự dọn vai cũ ở nhịp kế. */
		void vai(String ma) {
			HoSo.ghiChu(p(), "vai.ma", ma);
		}

		void vaoVai(String ma, String mon) {
			vai(ma);
			cam(mon);
			if (!DqVai.dangCam(p())) throw new IllegalStateException("cam " + mon + " ma vai " + ma + " chua co hieu luc");
		}

		/** Bấm một chiêu bằng lệnh người chơi, hồi đã xoá; true khi chiêu ra. */
		boolean chieu(String nut) throws ReflectiveOperationException {
			goi(ChieuVai.class, "xoa", new Class<?>[0]);
			if (nut.equals("cuoi")) vach(100);
			int truoc = daRa.size();
			LenhChoi.chay(p(), "vai chieu " + nut);
			return daRa.size() > truoc;
		}

		// ---------- mở, dọn ----------
		void bat(String k) {
			congTac.putIfAbsent(k, Bat.co(k)); // cha đã bật trước nên đọc ra đúng trạng thái riêng của con
			CongTac.dat(k, true);
		}

		void soan() {
			b.don(this::donTheGioi);
			b.don(this::donNguoi);
			b.don(() -> {
				for (String k : List.copyOf(congTac.keySet()).reversed()) CongTac.dat(k, congTac.get(k));
			});
			Difficulty kho = w.getDifficulty();
			b.don(() -> s.setDifficulty(kho, true));
			s.setDifficulty(Difficulty.NORMAL, true);
			for (String k : List.of("nd", "nd.vukhi", "nd.congcu", "bac", "vai", "g5.veinminer")) bat(k);
			for (String v : Kho2.tatCa("vai").keySet()) bat("vai." + v);
			ChieuVai.DaDung nghe = (q, v, c) -> {
				if (q == p()) daRa.add(c);
			};
			ChieuVai.DA_DUNG.add(nghe);
			b.don(() -> ChieuVai.DA_DUNG.remove(nghe));

			b.lam(() -> { // sàn có trước khi người vào, không thì người vào đầu rơi khỏi độ cao 200 trong lúc đợi người sau
				for (int x = -RONG; x <= RONG; x++) for (int z = TRUOC; z <= SAU; z++) dat(x, 0, z, DA);
			});
			for (String ten : List.of(TEN, BAN)) {
				b.lam(() -> b.lenh("player " + ten + " spawn at " + (goc.getX() + 0.5) + " " + (goc.getY() + 1) + " " + (goc.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival"));
				int[] n = {0};
				b.doi("nguoi gia " + ten + " vao", 400, () -> {
					nhac.cho("nguoi gia " + ten + " vao", n[0]++, 400);
					return b.nguoi(ten) != null;
				});
			}
			b.lam(() -> {
				for (ServerPlayer q : List.of(p(), ban())) q.setGameMode(GameType.SURVIVAL);
				chuanBi();
			});
			b.nghi(80); // người mới vào miễn đòn vài giây đầu
			denTam();
			theThu();
			chatCay();
			cauTam();
			gatTrong();
			nungTay();
			mocMinh();
			demRoi();
			thuanThu();
			laoChem();
			mocKeo();
			nemVe();
			baChieu();
			dungNguoiGuc();
			goiSuong();
			vachThietVe();
			honSoi();
			denTan();
			ketUocXa();
		}

		private void donTheGioi() {
			if (soiId != null) xoaSau(soiId); // trước donVat: bỏ rồi thì không còn phân biệt được với thú đang nằm ở chunk ngủ
			donVat();
			for (BlockPos o : giu) if (KhoiTam.la(w, o)) KhoiTam.go(w, o);
			for (ServerPlayer q : new ServerPlayer[] {p(), ban()}) if (q != null) q.setNoGravity(false);
			cu.forEach((o, st) -> {
				if (KhoiTam.la(w, o)) KhoiTam.go(w, o);
				w.setBlock(o, st, 18);
			});
			w.getEntitiesOfClass(ItemEntity.class, vungSan(), e -> true).forEach(Entity::discard);
		}

		/** Hỏi sổ của Overworld rồi Nether, hai chiều duy nhất bài này đưa thú tới. */
		private @Nullable Entity theoMa(UUID id) {
			Entity e = w.getEntity(id);
			ServerLevel dn = s.getLevel(Level.NETHER);
			return e == null && dn != null ? dn.getEntity(id) : e;
		}

		/** Thú thật được lưu cùng chunk: chunk đang ngủ thì đánh thức, đợi thú nạp lên rồi mới bỏ được. */
		private void xoaSau(UUID id) {
			int cx = goc.getX() >> 4, cz = goc.getZ() >> 4;
			Entity thuc = theoMa(id); // bài đứt lúc chủ ở Nether thì thú cũng ở bên ấy
			if (thuc != null) {
				thuc.discard();
				return;
			}
			for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) w.setChunkForced(cx + i, cz + k, true);
			Nhip2.lap(10, 20, n -> {
				Entity e = w.getEntity(id);
				if (e != null) e.discard();
				if (e == null && n < 19) return true;
				for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) w.setChunkForced(cx + i, cz + k, false);
				return false;
			});
		}

		private void donNguoi() throws ReflectiveOperationException {
			goi(ChieuVai.class, "xoa", new Class<?>[0]);
			for (String ten : List.of(TEN, BAN)) {
				ServerPlayer q = b.nguoi(ten);
				if (q == null) continue;
				khoe(q);
				q.getInventory().clearContent();
				UUID id = q.getUUID();
				((AttachmentTarget) q).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI")); // hồ sơ trống thì lúc ra không ghi bản sao
				b.lenh("player " + ten + " kill");
				Map<?, ?> bang = (Map<?, ?>) tinh(HoSo.class, "BANG");
				Nhip2.sau(40, () -> bang.remove(id));
			}
		}

		// ---------- 15 ----------
		private void theThu() {
			dongMoi(15);
			Entity[] ke = new Entity[4];
			lam(() -> {
				cam("cay_hiep_si_01");
				ke[0] = dan(-2, 2, false); // lệch khỏi đường tên, không thì nó hứng tên thay người
				ke[1] = con(EntityTypes.SKELETON, 0, 6);
				ke[2] = con(EntityTypes.CREEPER, 3, 3);
				ke[3] = con(EntityTypes.WARDEN, -4, 6);
				don(p(), 4, "mob_attack", ke[0]);
				float mat = p().getMaxHealth() - p().getHealth();
				kiem("doi chung: khong mo the thi an don", mat > 0, "mat " + so(mat) + " mau");
			});
			String[] ten = {"don can", "ten ban", "creeper no", "tieng thet warden"};
			for (int i = 0; i < 4; i++) {
				int k = i;
				double[] mau = new double[2];
				lam(() -> {
					ServerPlayer p = p();
					khoe(p);
					dung(p, 0, 0, 0);
					boolean ra = bam("the_thu");
					mau[0] = p.getHealth();
					mau[1] = ((LivingEntity) ke[k]).getHealth();
					if (!ra) throw new IllegalStateException("bam chuot phai ma The Thu khong ra");
					switch (k) {
						case 0 -> don(p, 4, "mob_attack", ke[0]);
						case 1 -> banTen((LivingEntity) ke[1], p);
						case 2 -> w.explode(ke[2], p.getX(), p.getY() + 0.5, p.getZ() + 1.8, 2, Level.ExplosionInteraction.NONE);
						default -> don(p, 10, "sonic_boom", ke[3]);
					}
				});
				nghi(6);
				lam(() -> {
					double dau = mau[0] - p().getHealth(), giua = p().getHealth();
					don(p(), 2, "mob_attack", ke[0]);
					double sau = giua - p().getHealth(), tra = mau[1] - ((LivingEntity) ke[k]).getHealth();
					kiem(ten[k] + ": chan dung mot lan", dau < 0.01 && sau > 0, "don dau mat " + so(dau) + ", don sau mat " + so(sau) + ", ke danh bi tra " + so(tra));
				});
				nghi(8); // qua hẳn cửa đỡ của lượt này
			}
			lam(() -> {
				boolean co = FabricLoader.getInstance().isModLoaded("mcendgame");
				boQua("luot " + (co ? "KHONG co" : "co") + " MCEndgame: may dang chay " + (co ? "co" : "khong co") + " mod ay, phai doi bo mod roi chay lai");
			});
		}

		// ---------- 16 ----------
		private void chatCay() {
			dongMoi(16);
			String mon = "riu_da_go";
			lam(() -> {
				CongTac.dat("g5.veinminer", false); // đào cả mạch của mod khác không được đếm nhầm vào chiêu
				cam(mon);
				trongCay(false);
				List<BlockPos> than = cot(0, 0), tuong = cot(1, 6);
				p().gameMode.destroyBlock(o(0, 1, 3));
				kiem("cay soi thuong nga du", conGo(than) == 0, "con " + conGo(than) + "/5 khuc");

				trongCay(true);
				cam(mon);
				p().gameMode.destroyBlock(o(0, 1, 3));
				int toiDa = (int) thamSo(mon, "chat_cay", "toi_da"), matThan = 4 - conGo(than), matTuong = 30 - conGo(tuong);
				kiem("tuong go dinh than: khong pha qua toi_da", matThan + matTuong <= toiDa && matThan + matTuong > 0, "tuong mat " + matTuong + "/30, than mat " + matThan + "/4, toi_da " + toiDa);

				trongCay(false);
				cam(mon);
				p().setShiftKeyDown(true);
				p().gameMode.destroyBlock(o(0, 1, 3));
				p().setShiftKeyDown(false);
				kiem("ngoi thi chi mat mot khuc", conGo(than) == 4, "con " + conGo(than) + "/5 khuc");
			});
		}

		private void trongCay(boolean coTuong) {
			BlockState go = Blocks.OAK_LOG.defaultBlockState(), la = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
			dat(0, 0, 3, Blocks.GRASS_BLOCK.defaultBlockState());
			for (int y = 4; y <= 6; y++) for (int x = -1; x <= 1; x++) for (int z = 2; z <= 4; z++) dat(x, y, z, la);
			for (int y = 1; y <= 5; y++) dat(0, y, 3, go);
			for (int x = 1; x <= 6; x++) for (int y = 1; y <= 5; y++) if (coTuong || x > 1 || y < 4) dat(x, y, 3, coTuong ? go : TRONG);
		}

		private List<BlockPos> cot(int x1, int x2) {
			List<BlockPos> ra = new ArrayList<>();
			for (int x = x1; x <= x2; x++) for (int y = 1; y <= 5; y++) ra.add(o(x, y, 3));
			return ra;
		}

		private int conGo(List<BlockPos> ds) {
			return (int) ds.stream().filter(o -> w.getBlockState(o).is(Blocks.OAK_LOG)).count();
		}

		// ---------- 17 ----------
		private final BlockPos[] den = new BlockPos[2];
		private int denLuc;

		private boolean laDen(BlockPos o) {
			return w.getBlockState(o).is(Blocks.LIGHT) && KhoiTam.la(w, o);
		}

		private void denTam() {
			dongMoi(17);
			lam(() -> {
				den[1] = dat(-6, 0, 1, Blocks.WATER.defaultBlockState());
				BlockPos dungNham = dat(-8, 0, 1, Blocks.LAVA.defaultBlockState());
				giu.addAll(List.of(den[1], dungNham, dat(-6, -1, 1, DA), dat(-8, -1, 1, DA)));
				cam("cuoc_den_dem");
				denLuc = Nhip2.tick();
				dung(p(), -6, 0, 0);
				den[0] = BlockPos.containing(p().getEyePosition().add(0, 0, 3));
				giu.add(den[0]);
				boolean ra = bam("den_tam");
				kiem("den dat trong khong khi", ra && laDen(den[0]), w.getBlockState(den[0]));
				nhin(Vec3.atBottomCenterOf(den[1]));
				ra = bam("den_tam");
				kiem("den dat trong nuoc nguon van ngam nuoc", ra && laDen(den[1]) && w.getFluidState(den[1]).isSource(), w.getBlockState(den[1]));
				dung(p(), -8, 0, 0);
				nhin(Vec3.atBottomCenterOf(dungNham));
				ra = bam("den_tam");
				// đèn chỉ nhận ô trống hoặc nước nguồn, đúng như dòng 17 của bảng
				kiem("nham vao dung nham thi tu choi, dung nham con nguyen", !ra && w.getBlockState(dungNham).is(Blocks.LAVA), w.getBlockState(dungNham));
				String k = w.dimension().identifier() + "|" + den[1].getX() + "|" + den[1].getY() + "|" + den[1].getZ();
				kiem("so khoi tam ghi o cu de mo lai server con tra duoc", SoTG.so("khoitam").has(k), SoTG.so("khoitam").get(k));
				boQua("luot tat server giua chung: bai chay trong server nen khong tu tat duoc; tat may luc dang co den, cau roi mo lai xem hai o ay");
			});
		}

		private void cauTam() {
			dongMoi(17);
			List<BlockPos> matCau = new ArrayList<>();
			int[] lau = {200};
			lam(() -> {
				cam("cuoc_bac_cau");
				int dai = (int) thamSo("cuoc_bac_cau", "cau_tam", "dai");
				lau[0] = (int) thamSo("cuoc_bac_cau", "cau_tam", "lau");
				dat(4, 0, 1, Blocks.WATER.defaultBlockState());
				dat(4, -1, 1, DA);
				dat(4, 0, 3, Blocks.LAVA.defaultBlockState());
				dat(4, -1, 3, DA);
				for (int z = 5; z <= dai; z++) dat(4, 0, z, TRONG);
				matCau.addAll(List.of(o(4, 0, 1), o(4, 0, 3)));
				for (int z = 5; z <= dai; z++) matCau.add(o(4, 0, z));
				dung(p(), 4, 0, 0);
				boolean ra = bam("cau_tam");
				long so = matCau.stream().filter(o -> KhoiTam.la(w, o) && w.getBlockState(o).is(Blocks.STAINED_GLASS.white())).count();
				kiem("cau trai qua nuoc, dung nham, khoang khong", ra && so == matCau.size(), so + "/" + matCau.size() + " o kinh, den duoi cau " + w.getBlockState(o(4, -1, 5)));
				dung(p(), 0, 0, 0);
			});
			cho("cau tan", 500, () -> matCau.stream().noneMatch(o -> KhoiTam.la(w, o)) && !KhoiTam.la(w, o(4, -1, 5)));
			lam(() -> {
				BlockState nuoc = w.getBlockState(o(4, 0, 1)), nham = w.getBlockState(o(4, 0, 3));
				long con = matCau.stream().filter(o -> KhoiTam.la(w, o) || w.getBlockState(o).is(Blocks.STAINED_GLASS.white())).count();
				boolean sachDen = !w.getBlockState(o(4, -1, 5)).is(Blocks.LIGHT);
				kiem("cau tan: het kinh, het den, nuoc va dung nham nguon tro lai", con == 0 && sachDen && nuoc.is(Blocks.WATER) && nuoc.getFluidState().isSource() && nham.is(Blocks.LAVA) && nham.getFluidState().isSource(),
					"con " + con + " o kinh sau " + lau[0] + " tick, " + nuoc + ", " + nham + ", duoi cau " + w.getBlockState(o(4, -1, 5)));
			});
		}

		private void denTan() {
			soanDong = 17;
			soanKhuc++;
			lam(() -> {
				if (den[0] == null || den[1] == null) throw new IllegalStateException("khuc dat den da hong nen khong co den de doi tan");
			});
			cho("den tan", 1400, () -> !KhoiTam.la(w, den[0]) && !KhoiTam.la(w, den[1]));
			lam(() -> {
				BlockState a = w.getBlockState(den[0]), n = w.getBlockState(den[1]);
				kiem("den tan: o trong lai trong, o nuoc lai la nuoc nguon", a.isAir() && n.is(Blocks.WATER) && n.getFluidState().isSource(), a + ", " + n + ", sau " + (Nhip2.tick() - denLuc) + " tick");
				giu.clear();
			});
		}

		// ---------- 18 ----------
		private void gatTrong() {
			BlockState ruong = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
			String hut = "cuocdat_hut_gat", keo = "linhcu_keo_tho_vuon";
			List<Cay> ds = List.of(
				new Cay("lua mi", hut, chin(Blocks.WHEAT), ruong, 9, Items.WHEAT, 9, 9, Items.WHEAT_SEEDS, 0, 27),
				new Cay("ca rot", keo, chin(Blocks.CARROTS), ruong, 9, Items.CARROT, 9, 36, null, 0, 0),
				new Cay("khoai", hut, chin(Blocks.POTATOES), ruong, 9, Items.POTATO, 9, 36, null, 0, 0),
				new Cay("cu den", keo, chin(Blocks.BEETROOTS), ruong, 9, Items.BEETROOT, 9, 9, Items.BEETROOT_SEEDS, 0, 27),
				new Cay("nam Dia Nguc", hut, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE), Blocks.SOUL_SAND.defaultBlockState(), 9, Items.NETHER_WART, 9, 27, null, 0, 0),
				new Cay("ca cao", keo, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.AGE, CocoaBlock.MAX_AGE).setValue(CocoaBlock.FACING, Direction.SOUTH), DA, 3, Items.COCOA_BEANS, 6, 6, null, 0, 0));
			for (Cay c : ds) {
				dongMoi(18);
				List<BlockPos> gocCay = new ArrayList<>();
				ItemEntity[] cuaBan = new ItemEntity[2];
				lam(() -> {
					cam(c.mon);
					boolean caCao = c.goc == 3;
					for (int x = -1; x <= 1; x++) for (int z = 2; z <= (caCao ? 2 : 4); z++) {
						dat(x, caCao ? 2 : 0, caCao ? 3 : z, caCao ? Blocks.JUNGLE_LOG.defaultBlockState() : c.dat);
						gocCay.add(dat(x, caCao ? 2 : 1, z, c.chin));
					}
					BlockPos nham = o(0, caCao ? 2 : 1, 2);
					nhin(Vec3.atLowerCornerOf(nham).add(c.chin.getShape(w, nham).bounds().getCenter()));
					if (c.ten.equals("lua mi")) {
						Vec3 v = Vec3.atCenterOf(nham);
						cuaBan[0] = ban().createItemStackToDrop(new ItemStack(Items.DIAMOND), false, true);
						cuaBan[1] = ban().createItemStackToDrop(new ItemStack(Items.EMERALD), true, false); // đúng cách game thả đồ của người vừa chết, kể cả 40 tick chờ nhặt
						for (ItemEntity e : cuaBan) {
							e.setPos(v);
							e.setDeltaMovement(Vec3.ZERO);
							w.addFreshEntity(e);
							vat.add(e);
						}
					}
					if (!bam("gat_trong")) throw new IllegalStateException("bam vao cay chin ma khong gat");
				});
				nghi(3);
				lam(() -> {
					long lai = gocCay.stream().filter(o -> w.getBlockState(o).is(c.chin.getBlock()) && !DongGatTrong.chin(w.getBlockState(o))).count();
					int qua = dem(c.qua), hat = c.hat == null ? 0 : dem(c.hat);
					kiem(c.ten + " (" + c.mon + "): gat va trong lai, khong mat, khong nhan doi", lai == c.goc && trong(qua, c.quaTu, c.quaDen) && trong(hat, c.hatTu, c.hatDen),
						"trong lai " + lai + "/" + c.goc + ", qua " + qua + " (phai " + c.quaTu + ".." + c.quaDen + "), hat " + hat + " (phai " + c.hatTu + ".." + c.hatDen + ")");
					kiem(c.ten + ": Hut Do dua ve tui", trongTui(c.qua) == qua && qua > 0, trongTui(c.qua) + "/" + qua + " trong tui");
					if (cuaBan[0] == null) return;
					kiem("do nguoi khac nem ra canh cay khong bi hut", !cuaBan[0].isRemoved() && trongTui(Items.DIAMOND) == 0, "kim cuong trong tui " + trongTui(Items.DIAMOND));
					kiem("do nguoi khac chet lam roi canh cay dung luc gat khong bi hut", !cuaBan[1].isRemoved() && trongTui(Items.EMERALD) == 0, "ngoc luc bao trong tui " + trongTui(Items.EMERALD));
				});
			}
		}

		private static BlockState chin(Block cay) {
			CropBlock c = (CropBlock) cay;
			return c.getStateForAge(c.getMaxAge());
		}

		// ---------- 19 ----------
		private void nungTay() {
			mach("sat", Blocks.IRON_ORE, Items.RAW_IRON, Items.IRON_INGOT, false);
			mach("sat, bat dao ca mach g5.veinminer", Blocks.IRON_ORE, Items.RAW_IRON, Items.IRON_INGOT, true);
			mach("dong", Blocks.COPPER_ORE, Items.RAW_COPPER, Items.COPPER_INGOT, false);
			mach("vang", Blocks.GOLD_ORE, Items.RAW_GOLD, Items.GOLD_INGOT, false);
		}

		private void mach(String ten, Block quang, Item tho, Item thoi, boolean caMach) {
			dongMoi(19);
			ItemEntity[] nem = new ItemEntity[1];
			lam(() -> {
				CongTac.dat("g5.veinminer", caMach);
				ItemStack cuoc = cam("cuoc_nung_quang");
				// cuốc này nền đá, game không cho đá nhả quặng vàng: mượn bậc sắt cho riêng lượt vàng để nhánh vàng của Nung Tay cũng được thử
				if (quang == Blocks.GOLD_ORE) cuoc.set(DataComponents.TOOL, Items.IRON_PICKAXE.components().get(DataComponents.TOOL));
				for (int i = 0; i < 8; i++) dat(i & 1, 1 + (i >> 1 & 1), 2 + (i >> 2), quang.defaultBlockState());
				nem[0] = ban().createItemStackToDrop(new ItemStack(tho, 5), false, true);
				nem[0].setPos(Vec3.atCenterOf(o(0, 1, 2)));
				nem[0].setDeltaMovement(Vec3.ZERO);
				nem[0].setNeverPickUp(); // không gộp với chồng khác nên số vẫn đọc được
				w.addFreshEntity(nem[0]);
				vat.add(nem[0]);
				if (caMach) { // mod đào mạch chỉ chạy khi người đào đang cúi; đập một khối, bảy khối kia phải do mod ấy phá
					p().setShiftKeyDown(true);
					p().setPose(Pose.CROUCHING);
					p().gameMode.destroyBlock(o(0, 1, 2));
				} else for (int i = 0; i < 8; i++) p().gameMode.destroyBlock(o(i & 1, 1 + (i >> 1 & 1), 2 + (i >> 2)));
			});
			nghi(caMach ? 20 : 2);
			lam(() -> {
				p().setShiftKeyDown(false);
				if (caMach) {
					int con = 0;
					for (int i = 0; i < 8; i++) if (w.getBlockState(o(i & 1, 1 + (i >> 1 & 1), 2 + (i >> 2))).is(quang)) con++;
					if (!FabricLoader.getInstance().isModLoaded("veinminer")) {
						boQua(ten + ": may khong co mod veinminer nen khong dao duoc ca mach");
						return;
					}
					kiem(ten + ": dap mot khoi vo ca mach", con == 0, "con " + con + "/8 khoi quang");
				}
				int a = dem(tho), t = dem(thoi);
				double phan = thamSo("cuoc_nung_quang", "nung_tay", "phan");
				String thay = "8 khoi ra " + (a + t) + " mon, " + t + " da nung, phan " + phan;
				kiem(ten + ": dung phan da nung, khong xet hai lan", dungPhan(t, a + t, phan) && (quang == Blocks.COPPER_ORE || a + t == 8), thay); // sắt, vàng không Gia Tài: mỗi khối đúng một
				ItemStack con = nem[0].getItem();
				kiem(ten + ": quang nguoi khac nem khong bi nung", !nem[0].isRemoved() && con.is(tho) && con.getCount() == 5, con);
			});
		}

		// ---------- 20 ----------
		private void mocMinh() {
			dongMoi(20);
			double[] gan = {99}, thap = {99}, cao = {0};
			Vec3 cham = new Vec3(goc.getX() + 0.5, goc.getY() + 9.5, goc.getZ() + 14);
			lam(() -> {
				tuong(-1, 1, 10, 14, 14);
				cam("cuoc_moc_minh");
				nhin(cham);
				if (!bam("moc_minh")) throw new IllegalStateException("moc khong ra");
			});
			Runnable xem = () -> {
				gan[0] = Math.min(gan[0], p().position().distanceTo(DongMocMinh.diemDen(cho(0, 0, 0).add(0, p().getEyeHeight(), 0), cham)));
				thap[0] = Math.min(thap[0], p().getHealth());
				cao[0] = Math.max(cao[0], p().getY() - goc.getY() - 1);
			};
			moiTick(30, xem);
			cho("cham dat sau khi moc", 100, () -> {
				xem.run();
				return p().onGround();
			});
			lam(() -> {
				kiem("Moc Minh toi sat dich", gan[0] < 1.5, "cach dich gan nhat " + so(gan[0]) + " khoi");
				kiem("Moc Minh roi xuong khong mat mau", p().onGround() && thap[0] >= p().getMaxHealth() - 0.01, "roi tu " + so(cao[0]) + " khoi, mau thap nhat " + so(thap[0]));
			});
		}

		private void demRoi() {
			dongMoi(20);
			lam(() -> {
				cam("cuoc_bac_cau");
				String k = ChayDong.khoaHoi(p().getUUID(), "dem_roi");
				ChayDong.HOI.bot(k, Nhip2.tick(), ChayDong.HOI.con(k, Nhip2.tick()));
			});
			nghi(25); // chiêu bị động gắn móc ở nhịp cầm món
			for (boolean duocDo : new boolean[] {true, false}) {
				lam(() -> {
					khoe(p());
					dung(p(), 0, 10, 0);
				});
				nghi(2);
				cho("roi cham san", 80, () -> p().onGround());
				lam(() -> {
					double mat = p().getMaxHealth() - p().getHealth();
					if (duocDo) kiem("Dem Roi: nga 10 khoi khong mat mau", p().onGround() && mat < 0.01, "mat " + so(mat));
					else kiem("Dem Roi: cu thu hai con hoi thi khong do", mat > 0, "mat " + so(mat));
				});
			}
		}

		private void thuanThu() {
			dongMoi(20);
			Mob[] ngua = new Mob[1];
			lam(() -> {
				for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) for (int y = 1; y <= 3; y++) if (x != 0 || y == 3) dat(x, y, z, DA);
				var n = con(EntityTypes.HORSE, 0, 8);
				n.setTamed(true);
				n.setOwner(p());
				ngua[0] = n;
				cam("xeng_do_thu");
			});
			nghi(5);
			lam(() -> {
				Vec3 truoc = ngua[0].position();
				boolean ra = bam("thuan_thu");
				double di = ngua[0].position().distanceTo(truoc);
				kiem("Thuan Thu trong ham 1x2: ngua o lai", !ra && di < 0.1 && ngua[0].isAlive(), "ngua dich " + so(di) + " khoi, chieu " + (ra ? "ra" : "khong ra"));
				kiem("cau bao luc chat noi ro cho chat", DongThuanThu.loiTuChoi(true, p().onGround()).contains("chật"), DongThuanThu.loiTuChoi(true, p().onGround()));
				traSan();
				ra = bam("thuan_thu");
				double cach = ngua[0].distanceTo(p());
				kiem("ra cho rong thi ngua ve ben chan", ra && cach < 1.5, "cach " + so(cach) + " khoi");
			});
		}

		// ---------- 21 ----------
		private void laoChem() {
			dongMoi(21);
			Mob[] m = new Mob[2];
			lam(() -> {
				tuong(1, 1, 3, 2, 9);
				m[0] = dan(-1, 4, false);
				m[1] = dan(1.85, 5, false);
				cam("doc_sa_mac_mat_bao");
			});
			nghi(2); // sức đánh của món vừa cầm vào người ở tick sau, bấm ngay thì chiêu đánh bằng sức tay không
			lam(() -> {
				if (!bam("lao_chem")) throw new IllegalStateException("Lao Chem khong ra");
			});
			nghi(16);
			lam(() -> {
				double xa = p().getZ() - cho(0, 0, 0).z, muon = thamSo("doc_sa_mac_mat_bao", "lao_chem", "xa");
				kiem("Lao Chem du quang", trong(xa, muon - 1, muon + 1.5), so(xa) + " khoi, khai " + so(muon));
				kiem("Lao Chem khong xuyen tuong", matMau(m[0]) > 0 && matMau(m[1]) == 0, "con tren duong mat " + so(matMau(m[0])) + ", con sau tuong mat " + so(matMau(m[1])));
			});
		}

		private static double matMau(LivingEntity e) {
			return e.getMaxHealth() - e.getHealth();
		}

		private void mocKeo() {
			dongMoi(21);
			Mob[] m = new Mob[1];
			lam(() -> {
				m[0] = dan(0, 7, true);
				cam("doc_san_chuong_xich_den");
			});
			nghi(2);
			lam(() -> {
				nhin(m[0].getBoundingBox().getCenter());
				if (!bam("moc_keo")) throw new IllegalStateException("Moc Keo khong ra");
			});
			nghi(25);
			lam(() -> {
				double cach = m[0].distanceTo(p());
				kiem("Moc Keo loi con quai ve gan", cach < 4 && matMau(m[0]) > 0, "tu 7 con " + so(cach) + " khoi, mat " + so(matMau(m[0])));
				donVat();
				tuong(-2, 2, 4, 3, 3);
				Mob sau = dan(0, 5, false);
				nhin(sau.getBoundingBox().getCenter());
				boolean ra = bam("moc_keo");
				kiem("Moc Keo khong moc xuyen tuong", !ra && matMau(sau) == 0, "chieu " + (ra ? "ra" : "khong ra") + ", con sau tuong mat " + so(matMau(sau)));
			});
		}

		private void nemVe() {
			dongMoi(21);
			String mon = "doc_bien_sau_do_doc";
			Mob[] m = new Mob[2];
			double[] truoc = new double[1];
			int[] lan = new int[1];
			lam(() -> {
				tuong(-3, 3, 4, 6, 6);
				m[0] = dan(0, 3, false);
				m[1] = dan(0, 7, false); // lưỡi quay đầu cách nó 1,5 khối: trong tầm quét, chỉ có tường che
				cam(mon);
			});
			nghi(2);
			lam(() -> {
				truoc[0] = m[0].getHealth();
				if (!bam("nem_ve")) throw new IllegalStateException("Nem Roi Ve khong ra");
			});
			moiTick(30, () -> {
				if (m[0].getHealth() < truoc[0] - 0.01) lan[0]++;
				truoc[0] = m[0].getHealth();
			});
			lam(() -> {
				kiem("Nem Roi Ve: trung mot lan luot di, mot lan luot ve, khong xuyen tuong", lan[0] == 2 && matMau(m[1]) == 0, "con truoc trung " + lan[0] + " lan, mat " + so(matMau(m[0])) + ", con sau tuong mat " + so(matMau(m[1])));
				int tui = 0;
				for (int i = 0; i < p().getInventory().getContainerSize(); i++) if (Mon2.ma(p().getInventory().getItem(i)).equals(mon)) tui++;
				int roi = w.getEntitiesOfClass(ItemEntity.class, vungSan(), e -> Mon2.ma(e.getItem()).equals(mon)).size();
				kiem("Nem Roi Ve: vu khi ve dung mot mon", tui == 1 && roi == 0 && Mon2.ma(p().getMainHandItem()).equals(mon), "trong tui " + tui + ", duoi dat " + roi);
				ghiChu(21, "trong ma, vu khi khong roi tay: luoi bay la hinh hat, nen khong co luc nao mat mon");
			});
		}

		// ---------- 22 ----------
		private void baChieu() {
			dongMoi(22);
			lam(() -> {
				ghiChu(22, "bai rieng cua khung vai chay bang /dq20-thu-vai, o day khong goi lai vi hai bai khong long nhau duoc");
				vai("hiep_si");
				boolean co = DqVai.dangCam(p());
				kiem("tay khong thi vai khong co hieu luc, chieu khong ra", Noi.vai.vai(p()).equals("hiep_si") && !co && !chieu("1"), "vai " + Noi.vai.vai(p()) + ", hieu luc " + co);
			});
			for (String v : Kho2.tatCa("vai").keySet()) motVai(v);
		}

		private void motVai(String v) {
			dongMoi(22);
			int[] loi = new int[1];
			int[] tu = new int[1];
			int[] can = {3};
			StringBuilder mat = new StringBuilder();
			Mob[] m = new Mob[1];
			lam(() -> {
				loi[0] = soLoiVai();
				tu[0] = daRa.size();
				vaoVai(v, "cay_" + v + "_12");
			});
			for (String nut : List.of("1", "2", "cuoi")) {
				lam(() -> {
					ServerPlayer p = p();
					khoe(p);
					khoe(ban());
					// Gặt cần đúng con vừa bị Xích Trói đóng ấn, các chiêu khác thì đánh con mới
					if (v.equals("phong_an_su") && nut.equals("2")) m[0].snapTo(cho(0, 0, 2.5), 180, 0);
					else {
						donVat();
						m[0] = dan(0, 2.5, true);
					}
					dung(p, 0, 0, 0);
					nhin(m[0].getBoundingBox().getCenter());
					if (v.equals("anh_sat") && nut.equals("2")) m[0].setHealth(m[0].getMaxHealth() * 0.15f);
					if (v.equals("te_tu")) {
						ban().setHealth(ban().getMaxHealth() * 0.5f);
						p.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
						if (nut.equals("cuoi") && !Guc.ep(ban(), true)) {
							can[0] = 2;
							boQua("tuyet ky Te Tu: may khong co mod guc nen khong ai de do day");
						}
					}
					chieu(nut);
				});
				nghi(v.equals("chu_su") && nut.equals("cuoi") ? 75 : nut.equals("1") ? 16 : 26);
				lam(() -> mat.append(mat.isEmpty() ? "" : ", ").append(so(matMau(m[0]))));
			}
			lam(() -> {
				List<String> ra = List.copyOf(daRa.subList(tu[0], daRa.size()));
				int them = soLoiVai() - loi[0];
				kiem(v + ": ba chieu deu ra, khong loi", ra.size() == can[0] && ra.contains("tuyet_ky") == (can[0] == 3) && them == 0, ra + ", con dan mat " + mat + ", loi vai them " + them);
				vach(50);
				vai("");
			});
			nghi(12);
			lam(() -> kiem(v + ": thoi vai thi vach ve 0", SoVai.vach(p()) == 0 && !DqVai.dangCam(p()), "vach " + so(SoVai.vach(p()))));
		}

		// ---------- 23 ----------
		private void dungNguoiGuc() {
			for (int bac : new int[] {12, 5}) {
				dongMoi(23);
				lam(() -> {
					vaoVai("te_tu", bac < 10 ? "cay_te_tu_0" + bac : "cay_te_tu_" + bac);
					if (!Guc.ep(ban(), true)) {
						boQua("bac " + bac + ": may khong co mod guc (hardcorerevival), khong dung duoc nguoi guc");
						return;
					}
					ban().setHealth(1); // mod gục giữ máu ở 1 trong từng tick gục; bài dựng dậy ngay trong tick này nên phải tự đặt
					boolean ra = chieu("cuoi");
					double phan = ban().getHealth() / ban().getMaxHealth(), muon = bac >= 8 ? 0.35 : 0.20;
					kiem("Te Tu bac " + bac + " do nguoi guc day", ra && !Guc.dangGuc(ban()) && Math.abs(phan - muon) < 0.03, "con guc " + Guc.dangGuc(ban()) + ", mau " + so(phan * 100) + " %, phai " + so(muon * 100) + " %");
					kiem("Te Tu bac " + bac + ": tuyet ky tru vach", SoVai.vach(p()) == 0, "vach " + so(SoVai.vach(p())));
				});
				nghi(5);
			}
		}

		// ---------- 24 ----------
		private void goiSuong() {
			dongMoi(24);
			Holder<MobEffect> doc = MobEffects.POISON, cham = MobEffects.SLOWNESS;
			lam(() -> {
				vaoVai("te_tu", "cay_te_tu_12");
				p().addEffect(new MobEffectInstance(doc, 200));
				boolean ra = chieu("2");
				kiem("doc 10 giay mat ngay", ra && !p().hasEffect(doc), "con doc " + p().hasEffect(doc));
			});
			nghi(20);
			lam(() -> p().addEffect(new MobEffectInstance(doc, 200)));
			nghi(2);
			lam(() -> kiem("doc dinh lai trong 4 giay mien cung mat", !p().hasEffect(doc), "con doc " + p().hasEffect(doc)));
			nghi(90); // hết hẳn lượt miễn cũ
			lam(() -> {
				p().addEffect(new MobEffectInstance(doc, MobEffectInstance.INFINITE_DURATION));
				boolean ra = chieu("2");
				kiem("doc vo han thi con nguyen", !ra && p().hasEffect(doc) && p().getEffect(doc).isInfiniteDuration(), "chieu " + (ra ? "ra" : "khong ra") + ", con doc " + p().hasEffect(doc));
				khoe(p());
				p().addEffect(new MobEffectInstance(cham, MobEffectInstance.INFINITE_DURATION, 0));
				p().addEffect(new MobEffectInstance(cham, 200, 1));
				boolean ngoaiHan = !p().getEffect(cham).isInfiniteDuration();
				ra = chieu("2");
				kiem("cham 10 giay de cham vo han: goi duoc phan co han", ngoaiHan && ra, "chieu " + (ra ? "ra" : "khong ra"));
				MobEffectInstance con = p().getEffect(cham);
				kiem("goi phan co han xong, cham vo han nam duoi hien lai", con != null && con.isInfiniteDuration() && con.getAmplifier() == 0, con == null ? "mat theo" : "cap " + con.getAmplifier() + ", vo han " + con.isInfiniteDuration());
			});
		}

		// ---------- 27 ----------
		private void vachThietVe() {
			dongMoi(27);
			Mob[] m = new Mob[2];
			double[] so = {99, 99, 0}; // chỗ zombie gần vách nhất, máu thấp nhất, số tên đã bắn
			double matVach = cho(0, 0, 2.5).z;
			lam(() -> {
				vaoVai("thiet_ve", "cay_thiet_ve_08_a");
				m[0] = con(EntityTypes.HUSK, 0, 6);
				m[0].setNoAi(false);
				m[1] = con(EntityTypes.SKELETON, 4, 9); // bắn chéo: zombie áp vách ở giữa không hứng tên thay vách
				m[1].getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); // ban ngày xương cháy nắng, phải sống hết khúc
				m[1].setHealth(m[1].getMaxHealth());
				boolean ra = chieu("cuoi");
				kiem("dung vach", ra && demVach() == 10, demVach() + " tam (9 kinh va mot xa ngang)");
			});
			int[] i = new int[1];
			moiTick(155, () -> {
				m[0].setTarget(p());
				if (Math.abs(m[0].getX() - p().getX()) < 4.5) so[0] = Math.min(so[0], m[0].getZ() - matVach);
				so[1] = Math.min(so[1], p().getHealth());
				if (i[0]++ % 12 != 0 || i[0] > 140) return;
				banTen(m[1], p());
				so[2]++;
			});
			lam(() -> {
				kiem("ten bi vach chan", so[2] >= 10 && so[1] >= p().getMaxHealth() - 0.01, (int) so[2] + " mui da ban, mau thap nhat " + so(so[1]));
				kiem("zombie khong lot qua vach", so[0] > 0 && so[0] < 2, "sat vach nhat con " + so(so[0]) + " khoi");
			});
			nghi(15);
			lam(() -> {
				kiem("het gio khong con tam vach nao", demVach() == 0, demVach() + " tam");
				m[0].discard();
				khoe(p());
				dung(p(), 0, 0, 0);
				banTen(m[1], p());
			});
			nghi(10);
			lam(() -> kiem("doi chung: het vach thi cung mui ten ay trung nguoi", matMau(p()) > 0, "mat " + so(matMau(p()))));
		}

		private int demVach() {
			return w.getEntitiesOfClass(Display.class, vungSan(), e -> e.entityTags().contains("dq2.vach")).size();
		}

		// ---------- 25, 26 ----------
		private final Wolf[] soi = new Wolf[1];
		private final double[] mauGoc = new double[1];
		private int honLuc;

		private List<Wolf> hon(ServerLevel l, AABB hop) {
			return l.getEntitiesOfClass(Wolf.class, hop, e -> e.isAlive() && e.entityTags().contains("dq2.giu.honthu"));
		}

		private void kiemUoc(String y, boolean dangUoc) {
			double muon = dangUoc ? mauGoc[0] * 1.6 : mauGoc[0];
			timSoi();
			if (soi[0] == null) kiem(y, false, "khong thay thu o chieu nao");
			else kiem(y, Math.abs(soi[0].getMaxHealth() - muon) < 0.01 && soi[0].getHealth() <= soi[0].getMaxHealth(), "mau " + so(soi[0].getHealth()) + "/" + so(soi[0].getMaxHealth()) + ", goc " + so(mauGoc[0])
				+ ", o " + soi[0].level().dimension().identifier().getPath() + " " + soi[0].blockPosition().toShortString());
		}

		/**
		 * Con thú đang sống thật: qua cổng chiều là game dựng một con mới cùng UUID, con cũ còn trong tay bài chỉ là xác giữ nguyên số cũ. Máy có hai mod
		 * dắt thú theo chủ (Followers Teleport Too kéo thú đứng quanh 50 khối, Companion kéo thú lúc chunk sắp ngủ); thú ngồi thì cả hai để yên.
		 */
		private void timSoi() {
			soi[0] = theoMa(soiId) instanceof Wolf x ? x : null;
		}

		private void choNgoi(boolean ngoi) {
			timSoi();
			if (soi[0] == null) throw new IllegalStateException("khong thay thu o chieu nao");
			soi[0].setOrderedToSit(ngoi);
		}

		private void honSoi() {
			dongMoi(25);
			lam(() -> {
				vaoVai("ngu_linh_su", "cay_ngu_linh_su_12");
				soi[0] = con(EntityTypes.WOLF, 2, 2);
				soi[0].tame(p());
				soiId = soi[0].getUUID();
			});
			nghi(2);
			lam(() -> {
				mauGoc[0] = soi[0].getMaxHealth();
				soi[0].setHealth(soi[0].getMaxHealth());
				boolean ra = chieu("1");
				honLuc = Nhip2.tick();
				List<Wolf> ds = hon(w, vungSan());
				kiem("Goi Bay ra ba hon soi", ra && ds.size() == 3, ds.size() + " con");
				kiem("hon soi khong duoc luu vao the gioi", !ds.isEmpty() && ds.stream().noneMatch(Entity::shouldBeSaved), ds.stream().filter(Entity::shouldBeSaved).count() + " con se bi luu");
				boQua("dem lai sau khi tat server: bai khong tu tat duoc server; phep kiem tren cho biet khong con nao duoc ghi xuong dia");
			});
			soanDong = 26;
			lam(() -> {
				boolean ra = chieu("2");
				if (!ra) throw new IllegalStateException("Ket Uoc khong ra");
				kiemUoc("Ket Uoc cong 60 % mau cho thu that", true);
			});
			soanDong = 25;
			lam(() -> {
				ServerLevel dn = s.getLevel(Level.NETHER);
				List<Wolf> ds = hon(w, vungSan());
				if (dn == null || ds.isEmpty()) {
					boQua("day sang Nether: " + (dn == null ? "may khong mo Nether" : "khong con hon soi nao"));
					return;
				}
				Vec3 den = new Vec3(goc.getX(), 100, goc.getZ());
				Entity ra = ds.getFirst().teleport(new TeleportTransition(dn, den, Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
				int ben = hon(dn, new AABB(den, den).inflate(8)).size();
				kiem("day sang Nether thi tan o cua", ra == null && ds.getFirst().isRemoved() && ben == 0, "ben Nether " + ben + " con, ben nay con " + hon(w, vungSan()).size());
			});
			cho("hon soi tu tan", 440, () -> hon(w, vungSan()).isEmpty());
			lam(() -> {
				int tuoi = Nhip2.tick() - honLuc, con = hon(w, vungSan()).size();
				kiem("sau 20 giay khong con hon soi nao", con == 0 && DqVai.dangCam(p()) && trong(tuoi, 390, 430), con + " con, tan het sau " + tuoi + " tick, vai con hieu luc " + DqVai.dangCam(p()));
			});
		}

		/** Ước vừa đứt thì phải nghỉ 20 giây; rời vai rồi nhận lại cho sổ của vai sạch, rồi kết ước lại. */
		private void uocLai(String y) {
			lam(() -> {
				dung(p(), 0, 0, 0);
				vai("");
			});
			nghi(12);
			lam(() -> vai("ngu_linh_su"));
			nghi(12);
			lam(() -> {
				if (!chieu("2")) throw new IllegalStateException(y + " khong ra");
				kiemUoc(y, true);
			});
		}

		private void ketUocXa() {
			soanDong = 26;
			ServerLevel dn = s.getLevel(Level.NETHER);
			lam(() -> kiemUoc("sau 20 giay uoc van con", true));
			if (dn == null) lam(() -> boQua("chu sang chieu khac: may khong mo Nether"));
			else for (boolean ngoi : new boolean[] {true, false}) {
				lam(() -> {
					choNgoi(ngoi);
					p().setNoGravity(true);
					p().teleportTo(dn, goc.getX() + 0.5, 250, goc.getZ() + 0.5, Set.of(), 0, 0, true); // trên nóc Nether, không chạm gì
				});
				nghi(14);
				lam(() -> {
					boolean ben = p().level() == dn;
					// đo trước khi về: thú đứng theo chủ sang, chủ về thì nó lại theo về
					if (ben) kiemUoc("chu sang chieu khac, thu dang " + (ngoi ? "ngoi" : "dung") + ": mau toi da cua thu ve goc", false);
					Vec3 c = cho(0, 0, 0);
					p().teleportTo(w, c.x, c.y, c.z, Set.of(), 0, 0, true);
					if (!ben) throw new IllegalStateException("nguoi gia khong sang duoc Nether");
				});
				uocLai(ngoi ? "Ket Uoc lan hai" : "Ket Uoc lan ba");
			}
			lam(() -> {
				choNgoi(true);
				soi[0].setHealth(soi[0].getMaxHealth()); // đầy máu lúc đi: từ đây tới lúc nạp lại không ai đụng vào nó, thiếu máu là có chỗ ăn mất
				for (ServerPlayer q : List.of(p(), ban())) {
					q.setNoGravity(true);
					q.teleportTo(goc.getX() + 600, 250, goc.getZ());
				}
			});
			nghi(14);
			lam(() -> {
				// chunk có thể ngủ trước nhịp nửa giây của vai: hệ số của ước là loại tạm nên mất cùng thú, phép đo sau khi nạp lại mới quyết
				timSoi();
				if (soi[0] == null) ghiChu(26, "chunk ngu truoc nhip cua vai, khong do duoc luc uoc dut; xem phep kiem sau khi nap lai");
				else kiemUoc("chu di xa: uoc dut truoc khi chunk ngu", false);
			});
			cho("chunk cua thu ngu", 600, () -> w.getEntity(soiId) == null);
			lam(() -> {
				if (w.getEntity(soiId) instanceof Entity e) ghiChu(26, "thu van thuc o " + e.blockPosition().toShortString() + ", san o " + goc.toShortString() + ": thu bi keo di khoi san thi do mod theo chu, con o san thi chunk dang bi giu");
				else ghiChu(26, "chunk da ngu, goi thu len lai");
				Vec3 c = cho(0, 0, 0);
				for (ServerPlayer q : List.of(p(), ban())) q.teleportTo(c.x, c.y, c.z);
			});
			cho("thu nap lai", 600, () -> w.getEntity(soiId) != null && w.isPositionEntityTicking(goc));
			lam(() -> {
				for (ServerPlayer q : List.of(p(), ban())) {
					q.setNoGravity(false);
					q.resetFallDistance();
				}
				if (!(w.getEntity(soiId) instanceof Wolf x)) throw new IllegalStateException("thu khong nap lai");
				soi[0] = x;
				kiemUoc("go chunk roi nap lai: mau toi da la goc, mau khong vuot tran", false);
				kiem("uoc dut giu nguyen ti le mau: thu ngoi yen van day mau", soi[0].getHealth() >= soi[0].getMaxHealth() - 0.01, "mau " + so(soi[0].getHealth()) + "/" + so(soi[0].getMaxHealth()) + ", hoi con " + soi[0].getAirSupply());
				boQua("luot tat server: bai khong tu tat duoc server; he so cua uoc la loai tam, khong ghi xuong dia nhu phep nap lai chunk o tren");
				vai("");
			});
			nghi(12);
		}
	}
}
