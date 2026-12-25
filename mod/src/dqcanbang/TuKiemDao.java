package dqcanbang;

import com.mojang.authlib.GameProfile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm đào mạch (mod Veinminer), chỉ có trên server thử: lệnh dq15-tukiem-dao, kết quả ở log, dòng [Thu].
 * Người giả là FakePlayer: Veinminer bắt PlayerBlockBreakEvents.BEFORE (gameMode.destroyBlock gọi) và xét "cúi" bằng isCrouching(),
 * không cần gói mạng hay mod client (client.require tắt) nên không cần người giả Carpet.
 */
final class TuKiemDao {
	private static final Logger LOG = LoggerFactory.getLogger("dqcanbang");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	/** Góc mạch quặng (khối đầu), cao trên trời gần gốc thế giới. */
	private static final BlockPos GOC = new BlockPos(32, 230, 32);
	private static final AABB VUNG = new AABB(GOC.getX() - 4, GOC.getY() - 3, GOC.getZ() - 4, GOC.getX() + 18, GOC.getY() + 5, GOC.getZ() + 9);
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Đồ và kinh nghiệm vừa sinh, kèm khoảng cách tới tâm khối đầu lúc sinh; null = không ghi. */
	private static List<Sinh> sinh;
	private static int cho;
	private static int dat;
	private static int hong;

	private interface Buoc {
		int chay() throws Exception; // trả về số tick đợi trước bước sau
	}

	private record Sinh(Entity vat, double xa) {}

	private TuKiemDao() {}

	static void khoiDong() {
		if (!BAT) return;
		// chạy sau pha mặc định: lúc đó Veinminer đã dời đồ xong
		Identifier sau = Identifier.fromNamespaceAndPath("dqcanbang", "thu-dao");
		ServerEntityEvents.ENTITY_LOAD.addPhaseOrdering(Event.DEFAULT_PHASE, sau);
		ServerEntityEvents.ENTITY_LOAD.register(sau, (e, w) -> {
			if (sinh != null && (e instanceof ItemEntity || e instanceof ExperienceOrb) && VUNG.inflate(8).contains(e.position()))
				sinh.add(new Sinh(e, e.position().distanceTo(Vec3.atCenterOf(GOC))));
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (cho > 0) {
				cho--;
				return;
			}
			while (cho == 0 && !VIEC.isEmpty()) {
				try {
					cho = VIEC.poll().chay();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi", e);
				}
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-dao")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		List<ChunkPos> ep = new ArrayList<>(); // chỉ những chunk bài này ép nạp, để trả lại đúng
		VIEC.add(() -> {
			for (int x = (int) VUNG.minX >> 4; x <= (int) VUNG.maxX >> 4; x++)
				for (int z = (int) VUNG.minZ >> 4; z <= (int) VUNG.maxZ >> 4; z++)
					if (w.setChunkForced(x, z, true)) ep.add(new ChunkPos(x, z));
			return 60;
		});
		VIEC.add(() -> {
			cauHinh();
			return 0;
		});

		int[] vo = new int[1];
		mach(w, 4, true, false, vo, 10);
		VIEC.add(() -> {
			double xa = sinh.stream().mapToDouble(Sinh::xa).max().orElse(-1);
			long xp = sinh.stream().filter(x -> x.vat() instanceof ExperienceOrb).count();
			int kc = kimCuong(w);
			kiem("cui dap mot khoi: vo ca mach 4", vo[0] == 4, vo[0]);
			kiem("moi mon roi va vien kinh nghiem sinh trong 1 khoi quanh tam khoi dau", !sinh.isEmpty() && xa <= 1, sinh.size() + " vat, xa nhat " + xa);
			kiem("du 4 kim cuong, co kinh nghiem", kc == 4 && xp >= 1, kc + " kim cuong, " + xp + " vien");
			return 0;
		});
		don(w);

		mach(w, 4, false, false, vo, 10);
		VIEC.add(() -> {
			kiem("khong cui thi chi vo 1 khoi", vo[0] == 1, vo[0]);
			return 0;
		});
		don(w);

		mach(w, 70, true, false, vo, 20);
		VIEC.add(() -> {
			kiem("mach 70: vo dung 64, con 6", vo[0] == 64, "vo " + vo[0] + ", con " + (70 - vo[0]));
			return 0;
		});
		don(w);

		mach(w, 4, true, true, vo, 100);
		VIEC.add(() -> {
			kiem("khoi dau sat dung nham, do con lai sau 5 giay (ghi so)", true, kimCuong(w) + "/4 kim cuong, vo " + vo[0] + " khoi");
			return 0;
		});
		don(w);

		VIEC.add(() -> {
			for (ChunkPos c : ep) w.setChunkForced(c.x(), c.z(), false);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
			return 0;
		});
	}

	/** Đọc giá trị Veinminer đang giữ trong RAM (jar lồng nên đi bằng reflection). */
	private static void cauHinh() throws ReflectiveOperationException {
		Object ql = Class.forName("de.miraculixx.veinminer.config.ConfigManager").getField("INSTANCE").get(null);
		Object st = ql.getClass().getMethod("getSettings").invoke(ql);
		Object gom = st.getClass().getMethod("getMergeItemDrops").invoke(st);
		Object tran = st.getClass().getMethod("getMaxChain").invoke(st);
		kiem("cau hinh dang nap: mergeItemDrops bat, maxChain 64", gom.equals(true) && tran.equals(64), "mergeItemDrops " + gom + ", maxChain " + tran);
	}

	/** Khối thứ i của mạch: hàng 14 khối theo x, xếp dần theo z. */
	private static BlockPos khoi(int i) {
		return GOC.offset(i % 14, 0, i / 14);
	}

	/** Dựng hộp đá kín chứa mạch n khối, người giả cầm cúp sắt đập khối đầu, đợi rồi đếm số khối đã vỡ. */
	private static void mach(ServerLevel w, int n, boolean cui, boolean dungNham, int[] vo, int tick) {
		VIEC.add(() -> {
			for (BlockPos p : BlockPos.betweenClosed(GOC.offset(-3, -1, -2), GOC.offset(15, 3, 6))) {
				BlockPos o = p.subtract(GOC);
				boolean vo2 = o.getX() == -3 || o.getX() == 15 || o.getZ() == -2 || o.getZ() == 6 || o.getY() == -1 || o.getY() == 3;
				w.setBlock(p, (vo2 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
			}
			for (int i = 0; i < n; i++) w.setBlock(khoi(i), Blocks.DIAMOND_ORE.defaultBlockState(), 2);
			if (dungNham) { // một ô dung nham ép sát mặt tây khối đầu, các mặt khác bịt đá
				BlockPos l = GOC.west();
				for (BlockPos p : List.of(l.west(), l.north(), l.south(), l.above())) w.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
				w.setBlockAndUpdate(l, Blocks.LAVA.defaultBlockState());
			}
			return 5;
		});
		VIEC.add(() -> {
			FakePlayer p = FakePlayer.get(w, new GameProfile(UUID.randomUUID(), "ThuDao")); // người mới mỗi ca để không vướng hồi chiêu
			p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
			p.setPos(GOC.getX() + 0.5, GOC.getY() + 1, GOC.getZ() + 0.5);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
			p.setShiftKeyDown(cui);
			p.setPose(cui ? Pose.CROUCHING : Pose.STANDING);
			sinh = new ArrayList<>();
			p.gameMode.destroyBlock(GOC);
			return tick;
		});
		VIEC.add(() -> {
			vo[0] = 0;
			for (int i = 0; i < n; i++) if (!w.getBlockState(khoi(i)).is(Blocks.DIAMOND_ORE)) vo[0]++;
			return 0;
		});
	}

	private static int kimCuong(ServerLevel w) {
		return w.getEntitiesOfClass(ItemEntity.class, VUNG, e -> e.getItem().is(Items.DIAMOND)).stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	private static void don(ServerLevel w) {
		VIEC.add(() -> {
			sinh = null;
			for (BlockPos p : BlockPos.betweenClosed(GOC.offset(-3, -1, -2), GOC.offset(15, 3, 6))) w.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
			w.getEntitiesOfClass(Entity.class, VUNG, e -> e instanceof ItemEntity || e instanceof ExperienceOrb).forEach(Entity::discard);
			return 5;
		});
	}
}
