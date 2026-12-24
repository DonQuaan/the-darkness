package soatmixin;

import java.util.TreeMap;
import java.util.TreeSet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.DedicatedServerModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;

/** Ép nạp mọi lớp mà mixin của các mod nhắm tới: mixin sai chỉ lộ khi lớp được dùng, ở đây lộ hết một lần. */
public final class Soat implements ClientModInitializer, DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("soatmixin");
	public void onInitializeClient() { chay(); }
	public void onInitializeServer() { chay(); }
	static Object truong(Object o, String ten) throws ReflectiveOperationException {
		var f = o.getClass().getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(o);
	}
	static void chay() {
		Thread t = new Thread(() -> {
			try { Thread.sleep(Long.getLong("soatmixin.cho", 45_000L)); } catch (InterruptedException e) { return; }
			var lop = new TreeSet<String>();
			try {
				Object tf = MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
				Object xl = truong(tf, "processor");
				for (String n : new String[] {"configs", "pendingConfigs"}) for (Object c : (java.util.Collection<?>) truong(xl, n)) lop.addAll(((IMixinConfig) c).getTargets());
			} catch (ReflectiveOperationException e) { LOG.error("[SoatMixin] khong doc duoc cau hinh", e); }
			var hong = new TreeMap<String, String>();
			if (lop.isEmpty()) hong.put("*", "không đọc được danh sách lớp nào, coi như chưa soát");
			int vang = 0;
			for (String l : lop) {
				try {
					Class.forName(l.replace('/', '.'), false, Soat.class.getClassLoader());
				} catch (ClassNotFoundException e) {
					vang++;
				} catch (Throwable e) {
					Throwable g = e;
					for (; g.getCause() != null && g.getCause() != g; ) g = g.getCause();
					hong.put(l, String.valueOf(g).replace('\n', ' '));
				}
			}
			LOG.info("[SoatMixin] lop {} | vang {} | HONG {}", lop.size(), vang, hong.size());
			hong.forEach((l, e) -> LOG.error("[SoatMixin] HONG {} :: {}", l, e.length() > 900 ? e.substring(0, 900) : e));
			LOG.info("[SoatMixin] XONG");
		}, "soatmixin");
		t.setDaemon(true);
		t.start();
	}
}
