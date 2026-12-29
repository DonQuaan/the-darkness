package dqcosu;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.SoVung;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Chỗ hố, quét chổi, nhận mẩu. */
final class HoKhai {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	/** Số chỗ thử quanh hộp công trình; hết thì hố nằm ở mốc. */
	static final int THU_CHO = 16;
	private static final int LE_VUONG = 8;
	private static final int CHENH_TOI_DA = 12;
	private static final int NHAC_XA = 32;
	private static final int NHAC_CACH = 5 * 60 * 20;
	private static final String[] THU = {"nhất", "hai", "ba", "tư", "năm", "sáu"};

	/** Cửa sang L4, bài thử tráo. */
	static BiConsumer<SoSu.Vu, ServerPlayer> coCong = Luan::coCong;

	private record Lop(SoSu.Vu v, String mau) {}

	/** Lớp đang quét dở của một hố; chỉ ở RAM, tắt server thì quét lại. */
	private static final class Luot {
		String khoa = "";
		int dem;
		int luc = Integer.MIN_VALUE / 2;
		final Map<UUID, ServerPlayer> ai = new LinkedHashMap<>();
	}

	private static final Map<String, Luot> LUOT = new HashMap<>();
	private static final Map<String, Integer> DA_NHAC = new HashMap<>();
	private static final Set<String> DA_GHI = new HashSet<>();

	private HoKhai() {}

	static void dangKy() {
		ServerChunkEvents.CHUNK_LOAD.register((w, k, moi) -> {
			if (DqCoSu.may == null || !CongTac.bat("cosu") || SoSu.so.ngung || w.dimension() != Level.OVERWORLD) return;
			doiChieu(w, k);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			LUOT.clear();
			DA_NHAC.clear();
			DA_GHI.clear();
			Hom.LAN.clear();
		});
	}

	/** Chunk gốc nạp mà không còn thấy công trình: ghi log một lần, hố vẫn giữ để vụ án không kẹt. */
	private static void doiChieu(ServerLevel w, LevelChunk k) {
		String goc = k.getPos().x() + "," + k.getPos().z() + "@";
		for (SoSu.DiTich d : SoSu.so.di.values()) {
			if (!d.id.startsWith(goc) || DA_GHI.contains(d.id)) continue;
			Registry<Structure> dk = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
			boolean thay = k.getAllStarts().entrySet().stream().anyMatch(e -> {
				Identifier ma = dk.getKey(e.getKey());
				return ma != null && ma.toString().equals(d.ct) && !e.getValue().getPieces().isEmpty();
			});
			if (!thay) {
				DA_GHI.add(d.id);
				LOG.warn("[CoSu] chunk goc khong con cong trinh cua di tich {}, van giu ho khai", d.ct);
			}
		}
	}

	/** Gọi mỗi nhịp khi hệ bật và sổ lành: nhắc người tới gần một hố chưa đào hết. */
	static void tick(MinecraftServer s) {
		if (s.getTickCount() % 20 != 0) return;
		int now = s.getTickCount();
		for (SoSu.DiTich d : SoSu.so.di.values()) {
			if (d.hoKhai == null || lopCon(d) == 0) continue;
			for (ServerPlayer p : s.overworld().players()) {
				double dx = p.getX() - d.hoKhai.getX() - 0.5, dz = p.getZ() - d.hoKhai.getZ() - 0.5;
				if (p.isSpectator() || dx * dx + dz * dz > NHAC_XA * NHAC_XA) continue;
				String k = p.getUUID() + "|" + d.id;
				Integer truoc = DA_NHAC.get(k);
				if (truoc != null && now - truoc < NHAC_CACH) continue;
				DA_NHAC.put(k, now);
				p.sendOverlayMessage(Component.literal("Đất ở đây từng có người ở. Cầm chổi quét thử."));
			}
		}
	}

	/** Người được đào, quét, mở hòm: còn sống, không sáng tạo, không khán giả, không gục. */
	static boolean duocLam(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Bấm vào ô chạm của một hố. */
	static void bam(ServerPlayer p, SoSu.DiTich d) {
		if (!duocLam(p)) {
			p.sendOverlayMessage(Component.literal("Lúc này bạn chưa đào được."));
		} else if (!p.getMainHandItem().is(Items.BRUSH)) {
			p.sendOverlayMessage(Component.literal("Cần chổi: lông vũ, thỏi đồng, que xếp dọc."));
		} else {
			quet(p, d);
		}
	}

	/** Một lượt quét; true = được tính. */
	static boolean quet(ServerPlayer p, SoSu.DiTich d) {
		if (!CongTac.bat("cosu") || DqCoSu.may == null || SoSu.so.ngung || !duocLam(p) || !p.getMainHandItem().is(Items.BRUSH)) return false;
		List<Lop> con = conLai(d);
		if (con.isEmpty()) return false;
		Lop lop = con.get(0);
		Luot l = LUOT.computeIfAbsent(d.id, k -> new Luot());
		String khoa = lop.v().ma + "/" + lop.mau();
		if (!l.khoa.equals(khoa)) {
			l.khoa = khoa;
			l.dem = 0;
			l.ai.clear();
		}
		int now = DqCoSu.may.getTickCount();
		if (now - l.luc < CauHinh.cachLuot) {
			// nhịp chờ tính chung cho cả hố: người cùng quét mà luôn bấm sau người kia vài tick vẫn phải có công ở lớp đang dở
			if (l.dem > 0) l.ai.put(p.getUUID(), p);
			return false;
		}
		l.luc = now;
		l.dem++;
		l.ai.put(p.getUUID(), p);
		p.getMainHandItem().hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
		if (l.dem < CauHinh.luotMoiLop) {
			p.sendOverlayMessage(Component.literal("Đang quét " + l.dem + "/" + CauHinh.luotMoiLop));
			return true;
		}
		xong(p, lop, l);
		VatSu.soat(DqCoSu.may.overworld());
		return true;
	}

	private static void xong(ServerPlayer p, Lop lop, Luot l) {
		SoSu.Vu v = lop.v();
		v.tim.put(lop.mau(), new LinkedHashSet<>(l.ai.keySet()));
		if (v.tt == SoSu.TrangThai.KIN) v.tt = SoSu.TrangThai.MO;
		// vụ đã khép thì không ai nhận thêm công
		if (v.tt != SoSu.TrangThai.XONG) {
			for (ServerPlayer cu : l.ai.values()) {
				ServerPlayer nay = DqCoSu.may.getPlayerList().getPlayer(cu.getUUID());
				coCong.accept(v, nay == null ? cu : nay);
			}
		}
		l.dem = 0;
		l.ai.clear();
		SoSu.luu();
		KichBan.Bo b = KichBan.bo(v.ma);
		int n = v.tim.size();
		String thu = n <= THU.length ? "thứ " + THU[n - 1] : "thứ " + n;
		DqCoSu.loa.accept(Component.literal(p.getGameProfile().name() + " tìm ra mẩu " + thu + " của vụ «" + (b == null ? v.ma : b.ten()) + "»")
			.withStyle(x -> x.withColor(ChatFormatting.GOLD).withInsertion("qt:hien"))
			.append(Component.literal(" [Mở hồ sơ]").withStyle(x -> x.withColor(ChatFormatting.AQUA).withInsertion("qt:hien").withClickEvent(new ClickEvent.RunCommand("/cosu")))));
	}

	/** Các lớp chưa đào ở di tích này: vụ đã khép xếp cuối, rồi vụ có thu nhỏ trước. */
	private static List<Lop> conLai(SoSu.DiTich d) {
		List<SoSu.Vu> vu = new ArrayList<>(SoSu.vuCua(d));
		vu.sort(Comparator.<SoSu.Vu, Boolean>comparing(v -> v.tt == SoSu.TrangThai.XONG).thenComparingInt(v -> {
			KichBan.Bo b = KichBan.bo(v.ma);
			return b == null ? Integer.MAX_VALUE : b.thu();
		}).thenComparing(v -> v.ma));
		List<Lop> ra = new ArrayList<>();
		for (SoSu.Vu v : vu) {
			for (String m : SoSu.mauO(v, d)) if (!v.tim.containsKey(m)) ra.add(new Lop(v, m));
		}
		return ra;
	}

	/** Số lớp còn đáng đi đào, dùng cho nhắc và chỉ đường: bỏ lớp của vụ đã khép vì quét không được công. */
	static int lopCon(SoSu.DiTich d) {
		return (int) conLai(d).stream().filter(l -> l.v().tt != SoSu.TrangThai.XONG).count();
	}

	/** Số lớp còn quét được, kể cả của vụ đã khép. */
	static int lopQuet(SoSu.DiTich d) {
		return conLai(d).size();
	}

	/** Số lượt đã tính của lớp đang quét dở (bài thử). */
	static int luotDo(SoSu.DiTich d) {
		Luot l = LUOT.get(d.id);
		return l == null ? 0 : l.dem;
	}

	static void quenLuot() {
		LUOT.clear();
	}

	/**
	 * Chỗ hố để dựng: tính lần đầu khi chunk đã nạp, vướng thì dời sang ứng viên kế, quá {@link #THU_CHO} lần thì nằm ở mốc.
	 * null = còn chunk chưa nạp. Không ép nạp.
	 */
	static @Nullable BlockPos cho(ServerLevel w, SoSu.DiTich d) {
		if (d.hoKhai != null) {
			if (d.lan >= THU_CHO || SoVung.vuong(w, d.hoKhai, LE_VUONG) == null) return d.hoKhai;
			d.hoKhai = null;
			d.lan++;
		}
		while (d.lan < THU_CHO) {
			int[] c = ungVien(w.getSeed(), d, d.lan);
			if (w.getChunkSource().getChunkNow(c[0] >> 4, c[1] >> 4) == null) return null;
			BlockPos p = new BlockPos(c[0], w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c[0], c[1]), c[1]);
			if (dungDuoc(w, d, p)) {
				d.hoKhai = p;
				SoSu.luu();
				return p;
			}
			d.lan++;
		}
		if (w.getChunkSource().getChunkNow(d.mx >> 4, d.mz >> 4) == null) return null;
		d.hoKhai = new BlockPos(d.mx, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, d.mx, d.mz), d.mz);
		SoSu.luu();
		return d.hoKhai;
	}

	private static boolean dungDuoc(ServerLevel w, SoSu.DiTich d, BlockPos p) {
		BlockPos nen = p.below();
		return Math.abs(p.getY() - d.hop[1]) <= CHENH_TOI_DA && w.getFluidState(p).isEmpty() && w.getFluidState(nen).isEmpty()
			&& w.getBlockState(nen).isFaceSturdy(w, nen, Direction.UP) && SoVung.vuong(w, p, LE_VUONG) == null;
	}

	/** {x, z} thứ lan, ngoài mép hộp 3-10 khối; tất định theo hạt thế giới và di tích. */
	private static int[] ungVien(long hat, SoSu.DiTich d, int lan) {
		RandomSource r = RandomSource.create((hat * 31 + d.id.hashCode()) * 31 + lan);
		int canh = r.nextInt(4), ra = 3 + r.nextInt(8);
		int x1 = d.hop[0], z1 = d.hop[2], x2 = d.hop[3], z2 = d.hop[5];
		if (canh < 2) return new int[] {x1 + r.nextInt(x2 - x1 + 1), canh == 0 ? z1 - ra : z2 + ra};
		return new int[] {canh == 2 ? x1 - ra : x2 + ra, z1 + r.nextInt(z2 - z1 + 1)};
	}
}
