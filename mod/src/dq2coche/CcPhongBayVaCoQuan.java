package dq2coche;

import dq2nen.*;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Phòng cơ quan: trong công trình, người chơi dựng một thử thách tạm (đèn theo thứ tự, bàn cân, bia bắn) rồi giải để lấy rương riêng. */
public final class CcPhongBayVaCoQuan implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int thuong = k.nguyen("thuong", 8), ngoc = k.nguyen("ngoc", 3), tran = k.nguyen("tran", 4), song = k.nguyen("song", 3600);
		java.util.function.Consumer<ServerPlayer> giai = p -> {
			PhongCoQuan ph = giu(k, p)[0];
			KhoiTam.go(chu(p));
			giu(k, p)[0] = null;
			if (k.tranGio(p, "phong", 1, tran) == 0) {
				Chu.chat(p, "Giờ này bạn đã nhận đủ quà phòng cơ quan. Chơi thêm một lát rồi dựng lại.", ChatFormatting.YELLOW);
				return;
			}
			k.soTheGioi().addProperty(ph.khoa + "|" + p.getUUID(), true);
			k.ghi();
			k.qua(p, "nl:tro_canh", thuong);
			k.qua(p, "minecraft:emerald", ngoc);
			Chu.chat(p, "Cơ quan mở ra, đây là phần thưởng riêng của bạn.", ChatFormatting.GREEN);
		};
		k.ra(p -> KhoiTam.go(chu(p)));
		k.moiNguoi(40, p -> {
			var c = CongTrinhDang.noi(p, p.blockPosition());
			String[] bao = k.nho(p, "bao", () -> new String[] {""});
			if (c != null && !bao[0].equals(c.khoa()) && !xong(k, p, c.khoa())) k.nhanh(p, "Nơi này giấu một phòng cơ quan. Mở Sổ Thắp Đêm, trang " + k.ten() + ", để dựng nó.", ChatFormatting.GOLD);
			if (c != null) bao[0] = c.khoa();
		});
		k.dungKhoi((p, tay, hit) -> {
			PhongCoQuan ph = giu(k, p)[0];
			int i = ph == null || ph.w != p.level() || Guc.dangGuc(p) ? -1 : ph.o.indexOf(hit.getBlockPos());
			if (i < 0 || !KhoiTam.la(ph.w, ph.o.get(i)) || ph.kieu == 2 || tay != net.minecraft.world.InteractionHand.MAIN_HAND) return InteractionResult.PASS; // bia rơm chỉ để bắn
			if (ph.bam(k, p, i)) giai.accept(p);
			return InteractionResult.SUCCESS;
		});
		k.moiNguoi(10, p -> {
			PhongCoQuan ph = giu(k, p)[0];
			if (ph == null) return;
			if (!KhoiTam.la(ph.w, ph.o.getFirst())) { // khối tạm hết giờ
				giu(k, p)[0] = null;
				Chu.chat(p, "Cơ quan đã tan. Mở Sổ Thắp Đêm để dựng lại.", ChatFormatting.YELLOW);
			} else if (ph.kieu == 2 && ph.w == p.level() && !Guc.dangGuc(p) && ph.ban(k, p)) giai.accept(p);
		});
		k.trang("minecraft:lodestone", (p, man) -> {
			var c = CongTrinhDang.noi(p, p.blockPosition());
			man.them(Khoi.dong("Mỗi công trình giấu một cơ quan. Giải xong được Tro Canh và ngọc lục bảo, tối đa " + tran + " phòng mỗi giờ chơi."));
			if (c == null) man.them(Khoi.dong("Bạn chưa đứng trong công trình nào.").mau("gray"));
			else if (xong(k, p, c.khoa())) man.them(Khoi.dong("Bạn đã phá giải phòng ở công trình này.").mau("green"));
			else man.them(Khoi.the(PhongCoQuan.meo(PhongCoQuan.kieu(c.khoa()))).nut("dung", "Dựng cơ quan"));
		}, (p, nut) -> {
			var c = CongTrinhDang.noi(p, p.blockPosition());
			if (!nut.equals("dung") || c == null || Guc.dangGuc(p) || xong(k, p, c.khoa())) return;
			KhoiTam.go(chu(p));
			PhongCoQuan ph = new PhongCoQuan(c.khoa(), p.level());
			if (!ph.datDo(p, song, chu(p))) {
				KhoiTam.go(chu(p));
				Chu.chat(p, "Chỗ này chật quá, ra chỗ rộng hơn trong công trình rồi dựng lại.", ChatFormatting.YELLOW);
				return;
			}
			giu(k, p)[0] = ph;
			Chu.chat(p, PhongCoQuan.meo(ph.kieu), ChatFormatting.GOLD);
			if (ph.kieu == 0) ph.nhay(k, p);
		});
	}

	private static PhongCoQuan[] giu(KhungCoChe k, ServerPlayer p) { return k.nho(p, "phong", () -> new PhongCoQuan[1]); }

	private static boolean xong(KhungCoChe k, ServerPlayer p, String khoa) { return k.soTheGioi().has(khoa + "|" + p.getUUID()); }

	private static UUID chu(ServerPlayer p) { return UUID.nameUUIDFromBytes(("cc113|" + p.getUUID()).getBytes(java.nio.charset.StandardCharsets.UTF_8)); }

	/** Một cơ quan đang dựng: đồ tạm, thứ tự đèn, bia đã trúng; kèm phần tính thuần. */
	static final class PhongCoQuan {
		final String khoa;
		final ServerLevel w;
		final int kieu;
		final List<BlockPos> o = new ArrayList<>();
		private final Set<Integer> trung = new HashSet<>();
		private final Set<UUID> tenGan = new HashSet<>(); // mũi bắn ở cự ly gần, lùi ra cũng không được tính
		private int buoc;
		private int[] thuTu;

		PhongCoQuan(String khoa, ServerLevel w) {
			this.khoa = khoa;
			this.w = w;
			kieu = kieu(khoa);
		}

		/** Đặt đồ của cơ quan lên nền trống quanh người chơi; false khi không đủ chỗ. */
		boolean datDo(ServerPlayer p, int song, UUID chu) {
			Block[] loai = kieu == 0 ? new Block[] {Blocks.SEA_LANTERN, Blocks.SHROOMLIGHT, Blocks.OCHRE_FROGLIGHT, Blocks.VERDANT_FROGLIGHT}
				: kieu == 1 ? new Block[] {Blocks.LODESTONE} : new Block[] {Blocks.HAY_BLOCK, Blocks.HAY_BLOCK, Blocks.HAY_BLOCK};
			for (BlockPos x : BlockPos.withinBoxByManhattanDistance(p.blockPosition(), 5, 1, 5)) {
				if (o.size() == loai.length) break;
				if (x.distSqr(p.blockPosition()) < 4 || !w.getBlockState(x).isAir() || !w.getBlockState(x.below()).isFaceSturdy(w, x.below(), net.minecraft.core.Direction.UP)) continue;
				// phải nhìn thấy được từ chỗ đứng, không đặt món cơ quan sau tường
				if (w.clip(new ClipContext(p.getEyePosition(), Vec3.atCenterOf(x), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
				if (o.stream().noneMatch(y -> y.distManhattan(x) < 2) && KhoiTam.dat(w, x, loai[o.size()].defaultBlockState(), song, chu)) o.add(x.immutable());
			}
			thuTu = thuTu(p.getRandom().nextLong(), o.size());
			return o.size() == loai.length;
		}

		void nhay(KhungCoChe k, ServerPlayer p) {
			if (!k.hoi(p, "nhay", 80)) return; // đang nháy thì không chồng lượt mới
			Nhip2.lap(15, thuTu.length, i -> {
				var c = Vec3.atCenterOf(o.get(thuTu[i]));
				w.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, c.x, c.y + 0.9, c.z, 20, 0.15, 0.2, 0.15, 0.01);
				w.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1, 0.8f + thuTu[i] * 0.2f);
				return k.bat();
			});
		}

		/** Bấm vào món thứ i; true khi giải xong. */
		boolean bam(KhungCoChe k, ServerPlayer p, int i) {
			if (kieu == 0) {
				buoc = tiep(thuTu, buoc, i);
				w.playSound(null, o.get(i), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1, buoc == 0 ? 0.5f : 1 + buoc * 0.2f);
				if (buoc == 0) {
					Chu.nhanh(p, "Sai thứ tự. Đèn nháy lại, nhìn kỹ rồi bấm từ đèn đầu.", ChatFormatting.RED);
					nhay(k, p);
				}
				return buoc == thuTu.length;
			}
			int so = p.getMainHandItem().isEmpty() ? 0 : p.getMainHandItem().getCount(), can = canNang(khoa);
			if (kieu == 1 && so != can) Chu.nhanh(p, "Bàn cân: " + (so < can ? "còn nhẹ quá." : "nặng quá rồi."), ChatFormatting.YELLOW);
			return kieu == 1 && so == can;
		}

		/** Xét mũi tên của người này cắm ở bia, chỉ tính khi đứng xa từ 5 ô; true khi đủ cả ba. */
		boolean ban(KhungCoChe k, ServerPlayer p) {
			for (int i = 0; i < o.size(); i++) {
				if (trung.contains(i) || !KhoiTam.la(w, o.get(i))) continue;
				var ten = w.getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class, new net.minecraft.world.phys.AABB(o.get(i)).inflate(0.4), a -> a.getOwner() == p && !tenGan.contains(a.getUUID()));
				if (ten.isEmpty()) continue;
				if (p.distanceToSqr(Vec3.atCenterOf(o.get(i))) < 25) {
					for (var a : ten) tenGan.add(a.getUUID());
					Chu.nhanh(p, "Đứng gần quá. Lùi ra ít nhất 5 ô rồi bắn lại.", ChatFormatting.YELLOW);
					continue;
				}
				trung.add(i);
				Chu.nhanh(p, "Trúng bia " + trung.size() + "/" + o.size() + ".", ChatFormatting.GREEN);
				w.playSound(null, o.get(i), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1, 1 + trung.size() * 0.2f);
			}
			return trung.size() == o.size();
		}

		static String meo(int kieu) {
			return kieu == 0 ? "Đèn theo thứ tự: bốn ngọn đèn nháy một lượt, bấm chuột phải đúng thứ tự ấy. Bấm sai thì đèn nháy lại."
				: kieu == 1 ? "Bàn cân: cầm một chồng đúng số món (từ 5 tới 40) rồi bấm vào đá nam châm, cân sẽ báo nặng hay nhẹ." : "Ba bia rơm: đứng xa ít nhất 5 ô, bắn trúng cả ba bó rơm.";
		}

		static int kieu(String khoa) { return Math.floorMod(khoa.hashCode() >> 3, 3); }

		static int canNang(String khoa) { return 5 + Math.floorMod(khoa.hashCode(), 36); }

		/** Bước kế của dãy đèn: đúng đèn thì tăng một, sai thì về 0. */
		static int tiep(int[] thuTu, int buoc, int bam) { return buoc < thuTu.length && thuTu[buoc] == bam ? buoc + 1 : 0; }

		/** Hoán vị của 0..n-1 theo hạt. */
		static int[] thuTu(long hat, int n) {
			var ds = new ArrayList<>(java.util.stream.IntStream.range(0, n).boxed().toList());
			Collections.shuffle(ds, new Random(hat));
			return ds.stream().mapToInt(Integer::intValue).toArray();
		}
	}

	/** Người chơi đang đứng ở công trình nào; dùng chung cho phòng cơ quan, rương khoá và hầm lối tắt. */
	static final class CongTrinhDang {
		/** Khoá riêng và hộp bao của một công trình. */
		record Cho(String khoa, BoundingBox hop) {}

		/** Công trình (của game lẫn của 2.0) có mảnh phủ ô này, chỉ đọc chunk đã nạp; null khi không có. */
		static Cho noi(ServerPlayer p, BlockPos o) { return noi(p.level(), o); }

		static Cho noi(ServerLevel w, BlockPos o) {
			if (!w.isLoaded(o)) return null;
			var sm = w.structureManager();
			for (var e : sm.getAllStructuresAt(o).entrySet()) for (long goc : e.getValue()) {
				var chunk = w.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(goc), net.minecraft.world.level.ChunkPos.getZ(goc));
				var s = chunk == null ? null : chunk.getStartForStructure(e.getKey());
				if (s != null && sm.structureHasPieceAt(o, s)) return new Cho(w.dimension().identifier() + "@" + goc, s.getBoundingBox());
			}
			return null;
		}
	}
}
