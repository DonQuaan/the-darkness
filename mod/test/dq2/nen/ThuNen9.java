package dq2nen;

import chung.Kiem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Khối tạm không cho ai món nào: phần tính trả ô, điểm chèn của các mixin giữ khối tạm, loại khối dữ liệu đang dùng. */
public class ThuNen9 {
	/** Một điểm chèn: lớp mixin, lớp game, tên và kiểu hàm, lời gọi bên trong (rỗng khi chèn ở đầu hàm). */
	private record Cho(String mixin, String lop, String ham, String goi) {}

	private static final String K = "Lnet/minecraft/world/level/block/state/BlockState;", O = "Lnet/minecraft/core/BlockPos;", W = "Lnet/minecraft/world/level/Level;",
		WA = "Lnet/minecraft/world/level/LevelAccessor;", TT = "Lnet/minecraft/world/entity/Entity;", BE = "Lnet/minecraft/world/level/block/entity/BlockEntity;",
		R = "Lnet/minecraft/util/RandomSource;", SW = "Lnet/minecraft/server/level/ServerLevel;";
	private static final List<Cho> CHO = List.of(
		new Cho("KhoiTamPhaMixin", "net/minecraft/world/level/Level", "destroyBlock(" + O + "Z" + TT + "I)Z", ""),
		new Cho("KhoiTamRoiMixin", "net/minecraft/world/level/block/Block", "updateOrDestroy(" + K + K + WA + O + "II)V", ""),
		new Cho("KhoiTamRoiMixin", "net/minecraft/world/level/block/Block", "dropResources(" + K + W + O + BE + TT + "Lnet/minecraft/world/item/ItemStack;)V", ""),
		new Cho("KhoiTamRoiMixin", "net/minecraft/world/level/block/Block", "getDrops(" + K + SW + O + BE + TT + "Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;", ""),
		new Cho("KhoiTamNuocMixin", "net/minecraft/world/level/material/FlowingFluid", "spreadTo(" + WA + O + K + "Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/FluidState;)V", ""),
		new Cho("KhoiTamLuaMixin", "net/minecraft/world/level/block/FireBlock", "checkBurnOut(" + W + O + "I" + R + "I)V", ""),
		new Cho("KhoiTamNhipMixin", "net/minecraft/server/level/ServerLevel", "tickBlock(" + O + "Lnet/minecraft/world/level/block/Block;)V", K + "tick(" + SW + O + R + ")V"),
		new Cho("KhoiTamEndermanMixin", "net/minecraft/world/entity/monster/Enderman$EndermanTakeBlockGoal", "tick()V", K + "is(Lnet/minecraft/tags/TagKey;)Z"),
		new Cho("KhoiTamSculkMixin", "net/minecraft/world/level/block/SculkVeinBlock", "attemptPlaceSculk(Lnet/minecraft/world/level/block/SculkSpreader;" + WA + O + R + ")Z", K + "is(Lnet/minecraft/tags/TagKey;)Z"),
		new Cho("KhoiTamBonMixin", "net/minecraft/world/item/BoneMealItem", "growCrop(Lnet/minecraft/world/item/ItemStack;" + W + O + ")Z", ""),
		new Cho("KhoiTamMutantMixin", "fuzs/mutantmonsters/common/world/entity/mutant/MutantEnderman", "canBlockBeHeld(" + W + O + K + "Lnet/minecraft/tags/TagKey;)Z", ""),
		new Cho("KhoiTamDuaMixin", "net/nicguzzo/wands/wand/Wand", "changeMinedBlock(" + O + K + "Z)Z", W + "getBlockState(" + O + ")" + K));

	/** Thế giới giả: chỉ nhớ khối đã đặt. */
	private static class TheGioi extends ServerLevel {
		private Map<BlockPos, BlockState> khoi;

		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public ResourceKey<Level> dimension() { return Level.OVERWORLD; }
		@Override public boolean isLoaded(BlockPos o) { return true; }
		@Override public BlockState getBlockState(BlockPos o) { return khoi.getOrDefault(o, Blocks.AIR.defaultBlockState()); }
		@Override public boolean setBlock(BlockPos o, BlockState s, int co, int sau) {
			khoi.put(o.immutable(), s);
			return true;
		}
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		traO();
		daoOTam();
		tronDuong();
		chen();
		khoiDangDung();
		Kiem.xong();
	}

	private static void traO() {
		BlockState trong = Blocks.AIR.defaultBlockState(), nuoc = Blocks.WATER.defaultBlockState(), co = Blocks.SHORT_GRASS.defaultBlockState();
		BlockState gach = Blocks.STONE_BRICKS.defaultBlockState(), den = Blocks.LIGHT.defaultBlockState();
		Kiem.dung("khoi tam bi xoa mat: o ve khoi cu", KhoiTam.traVe(trong, gach, co) == co, KhoiTam.traVe(trong, gach, co));
		Kiem.dung("khoi tam bi xoa mat, o von trong: van trong", KhoiTam.traVe(trong, gach, trong) == trong, "");
		BlockState coBo = Blocks.INFESTED_STONE_BRICKS.defaultBlockState();
		Kiem.dung("bo bac chui vao gach: van la khoi cua so, tra ve khoi cu", KhoiTam.traVe(coBo, gach, co) == co && KhoiTam.cuaMinh(coBo, gach), KhoiTam.traVe(coBo, gach, co));
		Kiem.dung("khoi co bo cua loai khac thi khong phai cua so", KhoiTam.traVe(Blocks.INFESTED_COBBLESTONE.defaultBlockState(), gach, co) == null, "");
		BlockState ngap = den.setValue(LightBlock.WATERLOGGED, true), can = den.setValue(LightBlock.WATERLOGGED, false);
		Kiem.dung("den dat trong nuoc: tra lai nuoc", KhoiTam.traVe(ngap, ngap, nuoc) == nuoc, "");
		Kiem.dung("nguoi choi da muc nuoc khoi den: khong tra them nuoc", KhoiTam.traVe(can, ngap, nuoc).isAir() && KhoiTam.traVe(trong, ngap, nuoc) == null, KhoiTam.traVe(can, ngap, nuoc));
		Kiem.dung("khoi nguoi choi dat de len: khong phai cua so", !KhoiTam.cuaMinh(Blocks.TORCH.defaultBlockState(), den) && KhoiTam.cuaMinh(ngap, can), "");
		Kiem.dung("so trong, khong phai the gioi server: khong giu", !KhoiTam.giu(null, BlockPos.ZERO, gach), "");
	}

	/** Khối người chơi đặt đè lên đèn vô hình: đào được ngay, không đợi sổ hết giờ; khối của sổ thì vẫn chặn. */
	private static void daoOTam() throws Exception {
		var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		TheGioi w = (TheGioi) ((sun.misc.Unsafe) f.get(null)).allocateInstance(TheGioi.class);
		w.khoi = new HashMap<>();
		BlockPos o = new BlockPos(3, 64, 5), q = o.east();
		UUID chu = new UUID(1, 2);
		BlockState den = Blocks.LIGHT.defaultBlockState(), co = Blocks.SHORT_GRASS.defaultBlockState(), da = Blocks.STONE.defaultBlockState();
		w.khoi.put(o, co);
		boolean dat = KhoiTam.dat(w, o, den, 100, chu) && KhoiTam.dat(w, q, da, 100, chu);
		Kiem.dung("khoi cua so: chan dao, o khong doi", dat && KhoiTam.dao(w, o) && KhoiTam.dao(w, q) && w.getBlockState(q) == da && KhoiTam.giu(w, q, da), w.khoi);
		w.khoi.put(o, da);
		Kiem.dung("khoi nguoi choi dat de len den vo hinh: dao duoc, roi do nhu thuong", !KhoiTam.dao(w, o) && !KhoiTam.giu(w, o, da), w.getBlockState(o));
		w.khoi.put(o, Blocks.AIR.defaultBlockState());
		KhoiTam.go(chu);
		Kiem.dung("nguoi choi dao xong, het gio: hai o ve khoi cu, so trong", w.getBlockState(o) == co && w.getBlockState(q).isAir() && !KhoiTam.la(w, o) && !KhoiTam.la(w, q), w.khoi);
	}

	/** Hai cửa của Block phải là cửa DUY NHẤT: mọi bản dropResources gọi về bản được chèn, và getDrops chỉ có một bản. */
	private static void tronDuong() throws Exception {
		ClassModel lop;
		try (InputStream v = ThuNen9.class.getResourceAsStream("/net/minecraft/world/level/block/Block.class")) {
			lop = ClassFile.of().parse(v.readAllBytes());
		}
		String cuoi = "(" + K + W + O + BE + TT + "Lnet/minecraft/world/item/ItemStack;)V";
		int ban = 0, dung = 0;
		for (MethodModel m : lop.methods()) if (m.methodName().equalsString("dropResources")) {
			ban++;
			if (m.methodType().equalsString(cuoi)) dung++;
			else for (CodeElement x : m.code().orElseThrow()) if (x instanceof InvokeInstruction g && g.name().equalsString("dropResources") && g.type().equalsString(cuoi)) dung++;
		}
		Kiem.dung("moi ban dropResources deu do ve ban duoc chan", ban >= 3 && dung == ban, dung + "/" + ban);
		Kiem.dung("getDrops theo o chi co mot ban", lop.methods().stream().filter(m -> m.methodName().equalsString("getDrops")).count() == 1, "");
	}

	/** Lớp của game nằm trong lớp nền; lớp của mod thì tìm trong thư mục mod của server, vắng thì null. */
	private static byte[] docLop(String lop) throws Exception {
		try (InputStream v = ThuNen9.class.getResourceAsStream("/" + lop + ".class")) {
			if (v != null) return v.readAllBytes();
		}
		for (String x : System.getProperty("java.class.path").split(File.pathSeparator)) {
			Path cha = Path.of(x).toAbsolutePath().getParent();
			if (cha == null || !cha.endsWith("server-mods")) continue;
			try (var ds = Files.newDirectoryStream(cha, "{mutantmonsters-,BuildingWands_}*.jar")) {
				for (Path j : ds) try (ZipFile z = new ZipFile(j.toFile())) {
					var e = z.getEntry(lop + ".class");
					if (e != null) return z.getInputStream(e).readAllBytes();
				}
			}
			break;
		}
		return null;
	}

	private static Path mod() {
		return Path.of(System.getProperty("dq2.res")).resolve("../..").normalize();
	}

	/** require = 0 nên chèn hụt thì game vẫn mở mà khối tạm lại rơi món: đối chiếu từng điểm chèn với jar thật. */
	private static void chen() throws Exception {
		String khai = String.valueOf(JsonParser.parseString(Files.readString(mod().resolve("dq2.mixins.json"))).getAsJsonObject().get("mixins"));
		for (Cho c : CHO) {
			String ma = Files.readString(mod().resolve("src/dq2nen/mixin/" + c.mixin + ".java")), ten = c.ham.substring(0, c.ham.indexOf('('));
			byte[] than = docLop(c.lop);
			if (than == null) {
				Kiem.dung(c.mixin + ": may nay khong co jar cua mod, chi xet duoc @Pseudo", !c.lop.startsWith("net/minecraft/") && ma.contains("@Pseudo") && ma.contains("require = 0"), c.lop);
				continue;
			}
			ClassModel lop = ClassFile.of().parse(than);
			List<MethodModel> cung = lop.methods().stream().filter(m -> m.methodName().equalsString(ten)).toList();
			MethodModel h = cung.stream().filter(m -> c.ham.equals(ten + m.methodType().stringValue())).findFirst().orElse(null);
			boolean neu = ma.contains("\"" + c.ham + "\"") || cung.size() == 1 && ma.contains("method = \"" + ten + "\"");
			long goi = 0;
			if (h != null) for (CodeElement x : h.code().orElseThrow()) if (x instanceof InvokeInstruction g && c.goi.equals("L" + g.owner().asInternalName() + ";" + g.name().stringValue() + g.type().stringValue())) goi++;
			Kiem.dung(c.mixin + " chen dung cho " + ten, h != null && neu && (c.goi.isEmpty() || goi == 1 && ma.contains(c.goi)) && ma.contains("require = 0"), "ham " + (h != null) + ", neu " + neu + ", goi " + goi);
			Kiem.dung(c.mixin + " khai o muc dung chung, dich dung lop", khai.contains('"' + c.mixin + '"') && (ma.contains("import " + c.lop.replace('/', '.') + ";") || ma.contains('"' + c.lop.replace('/', '.') + '"')), "");
		}
	}

	/** Nhịp ngẫu nhiên (băng tan, lá rụng) không có lớp chặn vì đường ấy chạy hàng nghìn lần mỗi tick: khối của dữ liệu không được thuộc loại này. */
	private static void khoiDangDung() throws Exception {
		Set<String> ten = new TreeSet<>();
		Path res = Path.of(System.getProperty("dq2.res"));
		for (JsonElement he : JsonParser.parseString(Files.readString(res.resolve("bang/he.json"))).getAsJsonObject().getAsJsonObject("muc").asMap().values()) ten.add(he.getAsJsonObject().get("khoi").getAsString());
		try (var ds = Files.newDirectoryStream(res.resolve("raid"), "cs_*.json")) {
			for (Path f : ds) {
				JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
				o.getAsJsonArray("khoi").forEach(x -> ten.add(x.getAsString()));
			}
		}
		Set<String> sai = new TreeSet<>();
		for (String x : ten) {
			Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(x));
			if (b == Blocks.AIR || b instanceof FallingBlock || b.defaultBlockState().isRandomlyTicking() || b.defaultBlockState().hasBlockEntity()) sai.add(x);
		}
		Kiem.dung("khoi tam trong du lieu: co that, khong tu doi theo nhip ngau nhien, khong roi tu do", ten.size() >= 14 && sai.isEmpty(), ten.size() + " khoi, sai " + sai);
	}
}
