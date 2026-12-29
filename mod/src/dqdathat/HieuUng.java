package dqdathat;

import dqchung.SuatTai;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.SoVung;
import dqchung.TreoMay;
import dqmaiam.DqMaiAm;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Tác dụng tạm (chỉ trong RAM) và ô nhớ (từ sổ): khai SoVung, Tụ, Soi, Ấm, đất ngân. */
final class HieuUng {
	/** theo = vùng bám theo người diễn. */
	record Tam(UUID chu, Viec4 viec, int x, int z, int r, int conGiay, boolean theo) {}

	private static final String CHIEU = Level.OVERWORLD.identifier().toString();
	/** Vùng theo người chỉ khai lại khi người lệch từ chừng này khối. */
	private static final int LECH_THEO = 4;
	private static final int SOI_YEN = 3;
	private static final long CHAM = 40_000_000L;
	/** Ba thẻ quặng game không khai hằng sẵn trong BlockTags. */
	private static final TagKey<Block> THAN = the("coal_ores"), DA_DO = the("redstone_ores"), LAPIS = the("lapis_ores");

	/** Thời gian trung bình một nhịp của server; bài thử tráo. */
	static LongSupplier nhipNs = () -> SuatTai.nhipNs(DqDatHat.may);

	/** Mỗi người một tác dụng tạm. */
	private static final Map<UUID, Tam> TAM = new LinkedHashMap<>();
	/** Chỗ của từng người ở nhịp giây trước. */
	private static final Map<UUID, Vec3> CHO_TRUOC = new LinkedHashMap<>();
	private static final Map<UUID, Integer> KHOM_YEN = new LinkedHashMap<>();
	private static final Map<UUID, Long> SOI_SAU = new LinkedHashMap<>();
	/** Khoá "uuid|ô|việc": đang đứng trong ô nhớ, và lúc được nghe ngân lần tới. */
	private static final Set<String> TRONG = new HashSet<>();
	private static final Map<String, Long> NGAN_SAU = new LinkedHashMap<>();
	private static List<SoVung.Vung> daKhai = List.of();
	private static long dongHo;

	private HieuUng() {}

	private static TagKey<Block> the(String ten) {
		return TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace(ten));
	}

	static void dangKy() {
		Dien.apDung = HieuUng::them;
		Dien.tat = HieuUng::tat;
		Ngam.doiNho = HieuUng::khaiLai;
	}

	static void them(ServerPlayer p, Tam t) {
		TAM.put(t.chu(), t);
		khaiLai();
	}

	/** Tắt mọi bài đang vang của việc v có tâm nằm trong ô o. */
	static void tat(String o, Viec4 v) {
		if (TAM.values().removeIf(t -> t.viec() == v && VungDat.khoa(new BlockPos(t.x(), 0, t.z())).equals(o))) khaiLai();
	}

	static void khaiLai() {
		List<SoVung.Vung> ds = new ArrayList<>();
		if (CongTac.bat("dathat")) {
			for (Tam t : TAM.values()) ds.add(vung(t.x(), t.z(), t.r(), t.viec()));
			if (CongTac.bat("dathat.ngam")) {
				for (SoHat.O o : SoHat.so.o.values()) {
					for (var e : o.nho.entrySet()) ds.add(vung(e.getValue().x, e.getValue().z, e.getValue().r, viec(e.getKey())));
				}
			}
		}
		if (ds.equals(daKhai)) return;
		daKhai = ds;
		SoVung.khai("dathat", ds);
	}

	private static SoVung.Vung vung(int x, int z, int r, Viec4 v) {
		SoVung.Loai loai = switch (v) {
			case LANG -> SoVung.Loai.LANG;
			case TU -> SoVung.Loai.TU;
			case SOI -> SoVung.Loai.SOI;
			case AM -> SoVung.Loai.AM_DAT;
		};
		return new SoVung.Vung(CHIEU, x, z, r, Map.of(loai, 1.0));
	}

	private static Viec4 viec(String ma) {
		for (Viec4 v : Viec4.values()) if (v.ma.equals(ma)) return v;
		throw new IllegalStateException("viec la trong so: " + ma);
	}

	static void moiGiay(MinecraftServer s) {
		List<ServerPlayer> ds = s.getPlayerList().getPlayers();
		dongHo += DqDatHat.heSoThu;
		if (!ds.stream().allMatch(TreoMay::dangTreo)) conLai();
		for (var e : TAM.entrySet()) {
			Tam t = e.getValue();
			ServerPlayer p = t.theo() ? s.getPlayerList().getPlayer(t.chu()) : null;
			if (p == null || p.level().dimension() != Level.OVERWORLD) continue;
			long dx = p.getBlockX() - t.x(), dz = p.getBlockZ() - t.z();
			if (dx * dx + dz * dz >= LECH_THEO * LECH_THEO) e.setValue(new Tam(t.chu(), t.viec(), p.getBlockX(), p.getBlockZ(), t.r(), t.conGiay(), true));
		}
		khaiLai();
		boolean cham = nhipNs.getAsLong() > CHAM;
		for (ServerPlayer p : ds) {
			UUID u = p.getUUID();
			Vec3 truoc = CHO_TRUOC.put(u, p.position());
			boolean yen = truoc != null && truoc.distanceToSqr(p.position()) < 0.01;
			if (p.level().dimension() != Level.OVERWORLD) {
				KHOM_YEN.remove(u);
				continue;
			}
			ngan(p);
			if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p) || TreoMay.dangTreo(p)) {
				KHOM_YEN.remove(u);
				continue;
			}
			if (trong(p, SoVung.Loai.AM_DAT)) am(p, yen);
			if (!cham && p.isShiftKeyDown() && trong(p, SoVung.Loai.TU)) tu(p);
			if (yen && p.isShiftKeyDown() && trong(p, SoVung.Loai.SOI)) {
				if (KHOM_YEN.merge(u, 1, Integer::sum) >= SOI_YEN && !cham) soi(p);
			} else {
				KHOM_YEN.remove(u);
			}
		}
	}

	private static void conLai() {
		for (var it = TAM.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Tam t = e.getValue();
			int con = t.conGiay() - DqDatHat.heSoThu;
			if (con <= 0) it.remove();
			else e.setValue(new Tam(t.chu(), t.viec(), t.x(), t.z(), t.r(), con, t.theo()));
		}
	}

	private static boolean trong(net.minecraft.world.entity.Entity e, SoVung.Loai l) {
		return SoVung.manh(CHIEU, e.getX(), e.getZ(), l) > 0;
	}

	private static void am(ServerPlayer p, boolean yen) {
		p.setTicksFrozen(0);
		// false chỉ là "không có gì để nạp" (maiam tắt, chưa có nhà, đang nghỉ ở lò, đã đầy)
		if (yen) DqMaiAm.napTuDat(p, CauHinh.amMoiGiay);
	}

	private static void tu(ServerPlayer p) {
		double tam = (double) CauHinh.tuTam * CauHinh.tuTam;
		p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(CauHinh.tuTam), a -> hien(a) && a.distanceToSqr(p) <= tam && trong(a, SoVung.Loai.TU))
			.stream().sorted(Comparator.comparingDouble((Animal a) -> a.distanceToSqr(p))).limit(CauHinh.tuToiDa)
			.forEach(a -> a.getNavigation().moveTo(p, 1.0));
	}

	/** Thú hiền chưa thuộc về ai. */
	private static boolean hien(Animal a) {
		if (!a.isAlive() || a instanceof Enemy || a.isLeashed() || a.hasCustomName()) return false;
		return !(a instanceof TamableAnimal t && t.isTame()) && !(a instanceof AbstractHorse h && h.isTamed());
	}

	/** Quét một lần mỗi soiCach giây, có hay không có quặng đều tính. Chỉ chunk đã nạp. */
	private static void soi(ServerPlayer p) {
		UUID u = p.getUUID();
		if (dongHo < SOI_SAU.getOrDefault(u, 0L)) return;
		SOI_SAU.put(u, dongHo + CauHinh.soiCach);
		ServerLevel w = p.level();
		BlockPos giua = p.blockPosition();
		int r = CauHinh.soiTam;
		BlockPos gan = null;
		String ten = null;
		double nhat = (double) r * r;
		for (BlockPos q : BlockPos.betweenClosed(giua.offset(-r, -r, -r), giua.offset(r, r, r))) {
			double d = q.distSqr(giua);
			if (d > nhat) continue;
			var chunk = w.getChunkSource().getChunkNow(q.getX() >> 4, q.getZ() >> 4);
			if (chunk == null) continue;
			String t = quang(chunk.getBlockState(q));
			if (t == null) continue;
			gan = q.immutable();
			ten = t;
			nhat = d;
		}
		if (gan == null) return;
		if (!SoHat.so.cam.contains(u)) {
			Tieng.gui.accept(p, new ClientboundSoundPacket(HoDat.NUI.nhacCu.getSoundEvent(), SoundSource.RECORDS, gan.getX() + 0.5, gan.getY() + 0.5,
				gan.getZ() + 0.5, 1, 1, p.getRandom().nextLong()));
		}
		Tieng.chu.accept(p, Component.literal(Chu.hieuUng("soi").replace("{quang}", Chu.hieuUng(ten))));
	}

	/** Khoá chữ của quặng được đáp; null = không phải. Không quặng hiếm, không quặng của mod. */
	private static @Nullable String quang(BlockState st) {
		if (st.isAir() || !BuiltInRegistries.BLOCK.getKey(st.getBlock()).getNamespace().equals("minecraft")) return null;
		if (st.is(THAN)) return "than";
		if (st.is(BlockTags.IRON_ORES)) return "sat";
		if (st.is(BlockTags.COPPER_ORES)) return "dong";
		if (st.is(BlockTags.GOLD_ORES)) return "vang";
		if (st.is(DA_DO)) return "daDo";
		if (st.is(LAPIS)) return "lapis";
		return null;
	}

	/** Bước vào bán kính ô nhớ thì nghe khẽ bài đã làm nên nó, mỗi người mỗi ô nhớ cách nhau nganCach giây. */
	private static void ngan(ServerPlayer p) {
		if (!CongTac.bat("dathat.ngam")) return;
		UUID u = p.getUUID();
		for (var oDat : SoHat.so.o.entrySet()) {
			for (var e : oDat.getValue().nho.entrySet()) {
				SoHat.Nho n = e.getValue();
				String khoa = u + "|" + oDat.getKey() + "|" + e.getKey();
				double dx = p.getX() - n.x, dz = p.getZ() - n.z;
				if (dx * dx + dz * dz > (double) n.r * n.r) {
					TRONG.remove(khoa);
					continue;
				}
				// đang bận hay đã tắt tiếng thì chưa tính là đã bước vào
				if (TRONG.contains(khoa) || SoHat.so.cam.contains(u) || Nghe.dang(u) || Dien.dang(u)) continue;
				TRONG.add(khoa);
				if (dongHo < NGAN_SAU.getOrDefault(khoa, 0L)) continue;
				NGAN_SAU.put(khoa, dongHo + CauHinh.nganCach);
				String[] ij = oDat.getKey().split(",");
				Tieng.hen(List.of(p), new Vec3(n.x + 0.5, p.getY(), n.z + 0.5), VungDat.hoO(p.level(), Integer.parseInt(ij[0]), Integer.parseInt(ij[1])), n.bai.cau, 0.5F);
				String nguoi = SoHat.so.ten.getOrDefault(n.chu, Chu.hieuUng("nguoiTruoc"));
				// tên bài do người đặt nên thế vào sau cùng
				Tieng.chu.accept(p, Component.literal(Chu.hieuUng("ngan").replace("{nguoi}", nguoi).replace("{ten}", n.bai.ten)));
			}
		}
	}

	/** Người này thoát: vùng bám theo họ mất; thời gian chờ của Soi và ngân giữ nguyên. */
	static void roi(UUID u) {
		CHO_TRUOC.remove(u);
		KHOM_YEN.remove(u);
		TRONG.removeIf(k -> k.startsWith(u + "|"));
		if (TAM.containsKey(u) && TAM.get(u).theo()) {
			TAM.remove(u);
			khaiLai();
		}
	}

	/** Hệ tắt hay server dừng; DqDatHat tự rút vùng khỏi SoVung. */
	static void xoaHet() {
		TAM.clear();
		CHO_TRUOC.clear();
		KHOM_YEN.clear();
		SOI_SAU.clear();
		TRONG.clear();
		NGAN_SAU.clear();
		daKhai = List.of();
	}
}
