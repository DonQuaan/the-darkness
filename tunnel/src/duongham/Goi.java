package duongham;

import com.google.gson.JsonObject;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Ba kênh của màn hình chung (mod/chung/API.md), mỗi gói là một chuỗi JSON. */
final class Goi {
	/** Server từ chối gói dài hơn. */
	private static final int DAI_NHAN = 255;

	record GoiMan(String json) implements CustomPacketPayload {
		static final Type<GoiMan> TYPE = new Type<>(Identifier.fromNamespaceAndPath("dq", "man"));
		static final StreamCodec<ByteBuf, GoiMan> CODEC = ByteBufCodecs.STRING_UTF8.map(GoiMan::new, GoiMan::json);

		@Override
		public Type<GoiMan> type() {
			return TYPE;
		}
	}

	record GoiBam(String json) implements CustomPacketPayload {
		static final Type<GoiBam> TYPE = new Type<>(Identifier.fromNamespaceAndPath("dq", "bam"));
		static final StreamCodec<ByteBuf, GoiBam> CODEC = ByteBufCodecs.STRING_UTF8.map(GoiBam::new, GoiBam::json);

		@Override
		public Type<GoiBam> type() {
			return TYPE;
		}
	}

	record GoiMo(String json) implements CustomPacketPayload {
		static final Type<GoiMo> TYPE = new Type<>(Identifier.fromNamespaceAndPath("dq", "mo"));
		static final StreamCodec<ByteBuf, GoiMo> CODEC = ByteBufCodecs.STRING_UTF8.map(GoiMo::new, GoiMo::json);

		@Override
		public Type<GoiMo> type() {
			return TYPE;
		}
	}

	/** Màn tới lúc đang ở màn khác (đang tải, túi đồ, chat) thì giữ chừng này rồi mới bỏ. */
	private static final long GIU = 30_000;
	private static DuLieu.Man cho;
	static long choLuc;
	/** "Có gì mới": server gửi đúng một lần mỗi bản nên giữ tới khi màn trống, không có hạn và không bị màn khác đè. */
	private static DuLieu.Man coMoi;

	private Goi() {}

	static void khoiDong() {
		PayloadTypeRegistry.clientboundPlay().register(GoiMan.TYPE, GoiMan.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GoiBam.TYPE, GoiBam.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GoiMo.TYPE, GoiMo.CODEC);
		ClientPlayNetworking.registerGlobalReceiver(GoiMan.TYPE, (g, c) -> nhan(c.client(), g.json()));
	}

	/** Dữ liệu hỏng thì bỏ, ghi một dòng. Đang mở màn khác thì không chen ngang, chờ người chơi đóng. */
	static void nhan(Minecraft mc, String json) {
		DuLieu.Man man = DuLieu.doc(json);
		if (man == null) {
			System.err.println("[duongham] bo qua goi dq:man hong");
			return;
		}
		if (mc.gui.screen() instanceof ManHinhDq dang) {
			cho = null;
			dang.thay(man);
			return;
		}
		if (man.ma().equals("comoi")) coMoi = man;
		else {
			cho = man;
			choLuc = System.currentTimeMillis();
		}
		tick(mc);
	}

	/** Màn người chơi vừa hỏi hiện trước; "Có gì mới" hiện sau khi đóng nó. */
	static void tick(Minecraft mc) {
		if (mc.gui.screen() != null) return;
		if (cho != null && System.currentTimeMillis() - choLuc < GIU) mc.gui.setScreen(new ManHinhDq(cho));
		else if (coMoi != null) {
			mc.gui.setScreen(new ManHinhDq(coMoi));
			coMoi = null;
		}
		cho = null;
	}

	/** Rời server: màn đang chờ không còn đúng nữa. */
	static void quen() {
		cho = null;
		coMoi = null;
	}

	/** false: server này không có màn hình chung. */
	static boolean mo() {
		if (!ClientPlayNetworking.canSend(GoiMo.TYPE)) return false;
		ClientPlayNetworking.send(new GoiMo("{\"v\":1}"));
		return true;
	}

	static void bam(String ma, String nut) {
		JsonObject o = new JsonObject();
		o.addProperty("v", 1);
		o.addProperty("ma", ma);
		o.addProperty("nut", nut);
		String json = o.toString();
		if (json.length() <= DAI_NHAN && ClientPlayNetworking.canSend(GoiBam.TYPE)) ClientPlayNetworking.send(new GoiBam(json));
	}
}
