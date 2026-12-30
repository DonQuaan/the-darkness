package dqboss;

import chung.Kiem;
import dq2nen.LopDon;
import dq2nen.loi.LuatDon;
import java.io.File;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** Lì Đòn và đánh một mình ở chơi đơn: đi đúng đường thật, từ DlChoiDon.noi() tới LopDon.ap, và chỉ nối ở máy người chơi. */
public class ThuSucChoiDon {
	@SuppressWarnings("unchecked")
	private static <T> T vo(Class<T> k) throws Exception {
		Field u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		u.setAccessible(true);
		return (T) ((sun.misc.Unsafe) u.get(null)).allocateInstance(k);
	}

	private static void dat(Class<?> lop, String ten, Object vat, Object gia) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(vat, gia);
	}

	private static <T extends LivingEntity> T con(Class<T> k, ServerLevel w, String... the) throws Exception {
		T e = vo(k);
		dat(Entity.class, "uuid", e, UUID.randomUUID());
		dat(Entity.class, "tags", e, new HashSet<>(List.of(the)));
		dat(Entity.class, "level", e, w);
		dat(LivingEntity.class, "attributes", e, new AttributeMap(DefaultAttributes.getSupplier(k == ServerPlayer.class ? EntityTypes.PLAYER : EntityTypes.ZOMBIE)));
		return e;
	}

	/** Lớp đã đăng ký mang mã ấy. Hỏi thẳng vì đường người chơi đánh của LopDon.ap cần Fabric Loader chạy thật, bài thử không có. */
	private static LopDon.Lop lop(String ma) throws Exception {
		Field ds = LopDon.class.getDeclaredField("lop");
		ds.setAccessible(true);
		for (Object m : (List<?>) ds.get(null)) {
			Field ten = m.getClass().getDeclaredField("ma"), l = m.getClass().getDeclaredField("lop");
			ten.setAccessible(true);
			l.setAccessible(true);
			if (ma.equals(ten.get(m))) return (LopDon.Lop) l.get(m);
		}
		throw new IllegalStateException("chua dang ky " + ma);
	}

	/** Các hàm trong gói dqboss gọi (hay lấy tham chiếu tới) DlChoiDon.noi. */
	private static Set<String> aiGoiNoi() throws Exception {
		Set<String> ra = new TreeSet<>();
		var ds = ThuSucChoiDon.class.getClassLoader().getResources("dqboss");
		while (ds.hasMoreElements()) {
			var u = ds.nextElement();
			if (!"file".equals(u.getProtocol())) continue;
			for (File f : new File(u.toURI()).listFiles()) {
				if (!f.getName().endsWith(".class") || f.getName().startsWith("Thu")) continue;
				try (InputStream v = ThuSucChoiDon.class.getResourceAsStream("/dqboss/" + f.getName())) {
					for (var h : ClassFile.of().parse(v.readAllBytes()).methods()) h.code().ifPresent(c -> c.forEach(x -> {
						if (x instanceof InvokeInstruction g && g.owner().asInternalName().equals("dqboss/DlChoiDon") && g.name().equalsString("noi")
							|| x instanceof InvokeDynamicInstruction i && i.bootstrapArgs().toString().contains("DlChoiDon::noi")) ra.add(f.getName().replace(".class", "") + "." + h.methodName().stringValue());
					}));
				}
			}
		}
		return ra;
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		MinecraftServer s = (MinecraftServer) vo(Class.forName("net.minecraft.server.dedicated.DedicatedServer"));
		ServerLevel w = vo(ServerLevel.class);
		dat(ServerLevel.class, "server", w, s);
		ServerPlayer p = con(ServerPlayer.class, w);
		Zombie boss = con(Zombie.class, w, DqBoss.LINH), thuong = con(Zombie.class, w), long_ = con(Zombie.class, w, DqBoss.LINH, "quantri.spawner");
		var loai = Holder.direct(new DamageType("thu", 0.1f));
		DamageSource don = new DamageSource(loai, boss), donThuong = new DamageSource(loai, thuong), donLong = new DamageSource(loai, long_);

		SucBen suc = new SucBen(SucBen.So.GOC);
		SucBen.raid = e -> e == boss || e == long_ ? suc : null; // sổ của trận, thay cho một trận thật
		Kiem.gan("chưa nối (như server riêng): lớp 2.0 không tự bớt gì", LopDon.ap(p, don, 10), 10, 0);
		DlChoiDon.noi();
		Kiem.gan("nối rồi, chưa chết, sân đông: giữ nguyên", LopDon.ap(p, don, 10), 10, 1e-5);

		for (int i = 0; i < 3; i++) suc.chet(p);
		Kiem.gan("chết ba lần, sân đông: nhẹ 16 %", LopDon.ap(p, don, 10), 8.4, 1e-5);
		dat(SucBen.class, "thay", suc, new HashMap<>(Map.of(p.getUUID(), 0))); // sân chỉ thấy đúng người này
		float ba = LopDon.ap(p, don, 10);
		Kiem.gan("chết ba lần, đánh một mình: 0,84 x 0,8", ba, 6.72, 1e-5);
		Kiem.dung("lần chết thứ ba đưa đòn xuống dưới sàn 0,70 của bậc CO_CHE", ba < 7, ba);
		LuatDon coChe = new LuatDon(false, 10, 20);
		coChe.nhan(LuatDon.CO_CHE, SucBen.heSo(p, don));
		Kiem.gan("cùng hệ số ấy mà ở bậc CO_CHE thì kẹt ở 0,70", coChe.xong(), 7, 1e-9);
		suc.datLan(p.getUUID(), 20);
		Kiem.gan("chết nhiều: chạm đáy 0,5 x 0,8", LopDon.ap(p, don, 10), 4, 1e-5);

		Kiem.gan("quái ngoài trận: không nhẹ đi", LopDon.ap(p, donThuong, 10), 10, 0);
		Kiem.gan("quái lồng: 2.0 không đụng", LopDon.ap(p, donLong, 10), 10, 0);
		Kiem.gan("người đánh boss: không yếu đi", lop("boss_don.suc").he(new LopDon.Don(p, boss, new DamageSource(loai, p), true, false)), 1, 0);
		Kiem.dung("đòn kết liễu (Float.MAX_VALUE) giữ nguyên", LopDon.ap(p, don, Float.MAX_VALUE) == Float.MAX_VALUE, "");

		boolean lai = true;
		try {
			DlChoiDon.noi();
		} catch (IllegalStateException e) {
			lai = false;
		}
		Kiem.dung("gọi nối lần nữa: không đăng ký lớp hai lần", lai, "");
		Kiem.dung("noi() chỉ được gọi từ phiaNguoiChoi", aiGoiNoi().equals(Set.of("DlChoiDon.phiaNguoiChoi")), aiGoiNoi());
		Kiem.xong();
	}
}
