package dqmay;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/** Nội dung một hộp khối, dùng chung cho mẫu máy và bản chụp vùng cũ. Chỉ số = (y * dz + z) * dx + x nên đi tăng dần là đi từ dưới lên. */
final class Khoi {
	final int dx, dy, dz;
	/** null = mẫu không nói gì về ô này, giữ nguyên. */
	final BlockState[] o;
	final Map<Integer, CompoundTag> be = new HashMap<>();
	/** Mẫu: {pos, blockPos, nbt} tương đối. Bản chụp: nbt thực thể với toạ độ thật. */
	final List<CompoundTag> thucThe = new ArrayList<>();

	/**
	 * Bản chụp: cỏ và nửa dưới của cây cao hai ô ở lớp ngay dưới hộp, null = thứ khác. Máy che mất nắng thì cỏ hoá đất, cây mất nửa trên
	 * thì nửa dưới rụng theo; gỡ máy phải trả lại.
	 */
	private BlockState[] duoi;

	Khoi(int dx, int dy, int dz) {
		if (dx <= 0 || dy <= 0 || dz <= 0 || (long) dx * dy * dz > CauHinh.toiDaKhoi) throw new IllegalArgumentException("kich thuoc khong hop le " + dx + "x" + dy + "x" + dz);
		this.dx = dx;
		this.dy = dy;
		this.dz = dz;
		o = new BlockState[dx * dy * dz];
	}

	BlockPos vi(BlockPos goc, int i) {
		return goc.offset(i % dx, i / (dx * dz), i / dx % dz);
	}

	AABB hop(BlockPos goc) {
		return new AABB(goc.getX(), goc.getY(), goc.getZ(), goc.getX() + dx, goc.getY() + dy, goc.getZ() + dz);
	}

	/** Đọc structure NBT chuẩn, nâng phiên bản dữ liệu như game làm. */
	static Khoi mau(MinecraftServer s, CompoundTag tho) {
		CompoundTag t = DataFixTypes.STRUCTURE.updateToCurrentVersion(s.getFixerUpper(), tho, NbtUtils.getDataVersion(tho, 500));
		ListTag kt = t.getListOrEmpty("size");
		Khoi k = new Khoi(kt.getIntOr(0, 0), kt.getIntOr(1, 0), kt.getIntOr(2, 0));
		BlockState[] bang = bang(s, t.getListOrEmpty("palette"));
		ListTag ds = t.getListOrEmpty("blocks");
		for (int n = 0; n < ds.size(); n++) {
			CompoundTag b = ds.getCompoundOrEmpty(n);
			ListTag p = b.getListOrEmpty("pos");
			int x = p.getIntOr(0, -1), y = p.getIntOr(1, -1), z = p.getIntOr(2, -1);
			if (x < 0 || y < 0 || z < 0 || x >= k.dx || y >= k.dy || z >= k.dz) throw new IllegalArgumentException("khoi ngoai kich thuoc");
			int i = (y * k.dz + z) * k.dx + x;
			k.o[i] = bang[b.getIntOr("state", -1)];
			b.getCompound("nbt").ifPresent(c -> k.be.put(i, c));
		}
		ListTag e = t.getListOrEmpty("entities");
		for (int n = 0; n < e.size(); n++) k.thucThe.add(e.getCompoundOrEmpty(n));
		return k;
	}

	private static BlockState[] bang(MinecraftServer s, ListTag ds) {
		var khoi = s.registryAccess().lookupOrThrow(Registries.BLOCK);
		BlockState[] r = new BlockState[ds.size()];
		for (int i = 0; i < r.length; i++) {
			CompoundTag c = ds.getCompoundOrEmpty(i);
			r[i] = NbtUtils.readBlockState(khoi, c);
			// khối lạ bị đọc thành không khí: thà từ chối còn hơn dán máy thủng
			String ten = c.getStringOr("id", c.getStringOr("Name", ""));
			if (r[i].isAir() && !ten.endsWith("air")) throw new IllegalArgumentException("khong doc duoc khoi '" + ten + "'");
		}
		return r;
	}

	/** Chụp ô thứ i của hộp. */
	void chup(ServerLevel w, BlockPos goc, int i) {
		BlockPos p = vi(goc, i);
		o[i] = w.getBlockState(p);
		BlockEntity b = o[i].hasBlockEntity() ? w.getBlockEntity(p) : null;
		if (b != null) be.put(i, b.saveWithFullMetadata(w.registryAccess()));
	}

	private static boolean co(BlockState s) {
		return s.getBlock() instanceof net.minecraft.world.level.block.SpreadingSnowyBlock;
	}

	private static boolean nuaDuoi(BlockState s) {
		var nua = net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;
		return s.hasProperty(nua) && s.getValue(nua) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER;
	}

	void chupCo(ServerLevel w, BlockPos goc) {
		duoi = new BlockState[dx * dz];
		for (int i = 0; i < duoi.length; i++) {
			BlockState s = w.getBlockState(vi(goc, i).below());
			if (co(s) || nuaDuoi(s)) duoi[i] = s;
		}
	}

	void traCo(ServerLevel w, BlockPos goc, int co) {
		if (duoi == null) return;
		for (int i = 0; i < duoi.length; i++) {
			BlockPos p = vi(goc, i).below();
			if (duoi[i] == null) continue;
			BlockState nay = w.getBlockState(p);
			if (co(duoi[i]) ? nay.is(net.minecraft.world.level.block.Blocks.DIRT) : nay.isAir() || nay.is(net.minecraft.world.level.block.Blocks.WATER)) w.setBlock(p, duoi[i], co);
		}
	}

	static List<Entity> trongHop(ServerLevel w, AABB hop) {
		return w.getEntities((Entity) null, hop, e -> !(e instanceof Player) && hop.contains(e.position()));
	}

	void chupThucThe(ServerLevel w, BlockPos goc) {
		for (Entity e : trongHop(w, hop(goc))) {
			if (e.isPassenger()) continue; // đi cùng vật chở
			try (var loi = new ProblemReporter.ScopedCollector(DqMay.LOG)) {
				var ra = TagValueOutput.createWithContext(loi, w.registryAccess());
				if (e.save(ra)) thucThe.add(ra.buildResult());
			}
		}
	}

	void ghi(Path f) throws IOException {
		CompoundTag t = NbtUtils.addCurrentDataVersion(new CompoundTag());
		Map<BlockState, Integer> so = new HashMap<>();
		ListTag bang = new ListTag();
		java.util.function.Function<BlockState, Integer> them = s -> {
			bang.add(NbtUtils.writeBlockState(s));
			return bang.size() - 1;
		};
		int[] a = new int[o.length];
		for (int i = 0; i < o.length; i++) a[i] = so.computeIfAbsent(o[i], them);
		if (duoi != null) t.putIntArray("duoi", java.util.Arrays.stream(duoi).mapToInt(s -> s == null ? -1 : so.computeIfAbsent(s, them)).toArray());
		ListTag b = new ListTag();
		be.forEach((i, c) -> {
			CompoundTag m = new CompoundTag();
			m.putInt("i", i);
			m.put("nbt", c);
			b.add(m);
		});
		ListTag e = new ListTag();
		thucThe.forEach(e::add);
		t.putIntArray("kich", new int[] {dx, dy, dz});
		t.put("palette", bang);
		t.putIntArray("o", a);
		t.put("be", b);
		t.put("ent", e);
		Files.createDirectories(f.getParent());
		Path tam = f.resolveSibling(f.getFileName() + ".tmp");
		NbtIo.writeCompressed(t, tam);
		Files.move(tam, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
	}

	static Khoi doc(MinecraftServer s, Path f) throws IOException {
		CompoundTag t = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
		int[] kt = t.getIntArray("kich").orElseThrow(), a = t.getIntArray("o").orElseThrow();
		Khoi k = new Khoi(kt[0], kt[1], kt[2]);
		BlockState[] bang = bang(s, t.getListOrEmpty("palette"));
		for (int i = 0; i < k.o.length; i++) k.o[i] = bang[a[i]];
		t.getIntArray("duoi").ifPresent(d -> k.duoi = java.util.Arrays.stream(d).mapToObj(n -> n < 0 ? null : bang[n]).toArray(BlockState[]::new));
		ListTag b = t.getListOrEmpty("be"), e = t.getListOrEmpty("ent");
		for (int i = 0; i < b.size(); i++) k.be.put(b.getCompoundOrEmpty(i).getIntOr("i", 0), b.getCompoundOrEmpty(i).getCompoundOrEmpty("nbt"));
		for (int i = 0; i < e.size(); i++) k.thucThe.add(e.getCompoundOrEmpty(i));
		return k;
	}

	/** Toạ độ trong mẫu (tương đối) thành toạ độ thật. */
	static CompoundTag doiCho(CompoundTag mau, BlockPos goc) {
		CompoundTag n = mau.getCompoundOrEmpty("nbt").copy();
		ListTag p = mau.getListOrEmpty("pos"), moi = new ListTag();
		moi.add(DoubleTag.valueOf(goc.getX() + p.getDoubleOr(0, 0)));
		moi.add(DoubleTag.valueOf(goc.getY() + p.getDoubleOr(1, 0)));
		moi.add(DoubleTag.valueOf(goc.getZ() + p.getDoubleOr(2, 0)));
		n.put("Pos", moi);
		n.remove("UUID");
		ListTag b = mau.getListOrEmpty("blockPos");
		if (n.contains("block_pos")) n.putIntArray("block_pos", new int[] {goc.getX() + b.getIntOr(0, 0), goc.getY() + b.getIntOr(1, 0), goc.getZ() + b.getIntOr(2, 0)});
		return n;
	}
}
