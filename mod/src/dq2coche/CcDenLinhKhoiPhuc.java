package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Vung;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.Collection;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Đền linh khôi phục: gom tế phẩm vào đá chạm để dựng lại đền, cả vùng quanh đền được một phúc, quái quanh đó có con thành lính canh đền. */
public final class CcDenLinhKhoiPhuc implements CoChe {
	private static final String[] TEN = {"bánh mì", "thỏi vàng", "mảnh thạch anh tím"};

	@Override
	public void mo(KhungCoChe k) {
		int[] can = {k.nguyen("banh", 16), k.nguyen("vang", 8), k.nguyen("tinh_the", 6)};
		int cach = k.nguyen("cach", 96), toiDa = k.nguyen("toi_da", 32), thuong = k.nguyen("thuong", 2), tran = k.nguyen("tran", 40);
		double banKinh = k.so("ban_kinh", 48), tiLe = k.so("ti_le_canh", 0.3), mau = k.so("mau_them", 0.5);
		// sổ thế giới: "chiều|x|y|z" -> số bánh, vàng, thạch anh đã góp
		k.dungKhoi((p, tay, o) -> {
			ServerLevel w = p.level();
			BlockPos b = o.getBlockPos();
			if (tay != InteractionHand.MAIN_HAND || !daCham(w.getBlockState(b)) || Guc.dangGuc(p)) return InteractionResult.PASS;
			ItemStack s = p.getItemInHand(tay);
			// phải ngồi mới góp: đang ăn bánh mà nhìn vào tường gạch chạm thì không bị lấy mất
			int i = !p.isShiftKeyDown() ? -1 : s.is(Items.BREAD) ? 0 : s.is(Items.GOLD_INGOT) ? 1 : s.is(Items.AMETHYST_SHARD) ? 2 : -1;
			String chieu = w.dimension().identifier().toString(), khoa = chieu + "|" + b.getX() + "|" + b.getY() + "|" + b.getZ();
			JsonObject ds = den(k);
			JsonArray d = ds.getAsJsonArray(khoa);
			if (i < 0 || d != null && du(da(d), can)) {
				if (d != null) Chu.nhanh(p, du(da(d), can) ? "Đền đang sáng, phúc trải rộng " + Math.round(banKinh) + " khối quanh đây." : tienDo(da(d), can) + " Ngồi xuống bấm để góp.", ChatFormatting.GOLD);
				return InteractionResult.PASS;
			}
			if (d == null) {
				String cu = ds.keySet().stream().filter(x -> gan(x, chieu, b.getX(), b.getZ(), cach)).findFirst().orElse(null);
				boolean mat = cu != null && w.isLoaded(cho(cu)) && !daCham(w.getBlockState(cho(cu))); // khối đền cũ đã bị phá
				if (cu != null && !mat || cu == null && ds.size() >= toiDa) {
					Chu.nhanh(p, cu == null ? "Thế giới đã đủ đền." : "Đã có đền ở " + cho(cu).toShortString() + ", đền mới phải cách nó hơn " + cach + " khối.", ChatFormatting.GRAY);
					return InteractionResult.SUCCESS;
				}
				if (cu != null) d = ds.remove(cu).getAsJsonArray(); // tế phẩm đã góp chuyển sang khối mới
				else {
					d = new JsonArray();
					for (int j = 0; j < can.length; j++) d.add(0);
				}
				ds.add(khoa, d);
			}
			int lay = nhan(da(d)[i], can[i], s.getCount());
			d.set(i, new com.google.gson.JsonPrimitive(da(d)[i] + lay));
			s.shrink(lay);
			k.ghi();
			Chu.chat(p, du(da(d), can) ? "Đền linh sáng lại. Phúc " + phuc(Vung.cua(w, b.above()))[1] + " trải quanh đền, quái gần đó có con thành lính canh."
				: (lay == 0 ? "Đã đủ " + TEN[i] + ". " : "Đặt " + lay + " " + TEN[i] + " lên đền. ") + tienDo(da(d), can), ChatFormatting.GOLD);
			return InteractionResult.SUCCESS;
		});
		k.moiNguoi(60, p -> {
			ServerLevel w = p.level();
			for (var e : den(k).entrySet()) {
				BlockPos o = cho(e.getKey());
				if (!e.getKey().startsWith(w.dimension().identifier() + "|") || !du(da(e.getValue().getAsJsonArray()), can) || !trong(o.getX(), o.getZ(), p.getBlockX(), p.getBlockZ(), banKinh)) continue;
				if (!w.isLoaded(o) || !daCham(w.getBlockState(o))) continue;
				String[] ph = phuc(Vung.cua(w, o.above())); // hỏi phía trên: trong lòng khối đặc thì không thấy trời
				BuiltInRegistries.MOB_EFFECT.get(Identifier.withDefaultNamespace(ph[0])).ifPresent(h -> p.addEffect(new MobEffectInstance(h, 300, 0, true, false, true)));
				if (k.hoi(p, "bao", 6000)) k.nhanh(p, "Đền linh che chở: " + ph[1] + ".", ChatFormatting.GOLD);
				for (Mob m : w.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), q -> q instanceof Enemy && q.isAlive() && !q.hasCustomName() && q.getMaxHealth() <= 100
					&& thuong(q.entityTags()) && !q.entityTags().contains("dq2.canhden.xet") && trong(o.getX(), o.getZ(), q.getBlockX(), q.getBlockZ(), banKinh))) {
					m.addTag("dq2.canhden.xet"); // mỗi con chỉ rút một lần
					if (p.getRandom().nextDouble() < tiLe) phong(m, mau);
				}
				break;
			}
		});
		k.haQuai((p, e, s) -> {
			if (!e.entityTags().contains("dq2.canhden") || Guc.dangGuc(p)) return;
			HoSo.congSo(p, k.khoa("linh"), 1);
			int duoc = k.tranGio(p, "canh", thuong, tran);
			if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
		});
		k.trang("minecraft:candle", (p, man) -> {
			man.them(Khoi.dong("Ngồi xuống rồi bấm vào gạch đá, đá phiến sâu hoặc sa thạch chạm khắc khi cầm bánh mì, thỏi vàng hay mảnh thạch anh tím. Cả bàn góp chung được."))
				.them(Khoi.dong("Đền sáng thì quanh " + Math.round(banKinh) + " khối được phúc theo vùng đất, lính canh đền bị hạ rơi Tro Canh."))
				.them(Khoi.dong("Lính canh đền bạn đã hạ: " + HoSo.docSo(p, k.khoa("linh"))).mau("gold"));
			String chieu = p.level().dimension().identifier() + "|";
			den(k).entrySet().stream().filter(e -> e.getKey().startsWith(chieu)).limit(32).forEach(e -> {
				BlockPos o = cho(e.getKey());
				int[] a = da(e.getValue().getAsJsonArray());
				man.them(Khoi.thanh("Đền tại " + o.toShortString() + (du(a, can) ? ": đang sáng" : ". " + tienDo(a, can)), (a[0] + a[1] + a[2]) / (double) (can[0] + can[1] + can[2])));
			});
		}, (p, nut) -> {});
	}

	private static JsonObject den(KhungCoChe k) {
		if (!k.soTheGioi().has("den")) k.soTheGioi().add("den", new JsonObject());
		return k.soTheGioi().getAsJsonObject("den");
	}

	/** Chỗ của đền mang khoá "chiều|x|y|z". */
	static BlockPos cho(String khoa) {
		String[] x = khoa.split("\\|");
		return new BlockPos(Integer.parseInt(x[1]), Integer.parseInt(x[2]), Integer.parseInt(x[3]));
	}

	/** Đền mang khoá này cùng chiều và cách (x, z) không quá cach khối theo mặt bằng. */
	static boolean gan(String khoa, String chieu, int x, int z, double cach) {
		return khoa.startsWith(chieu + "|") && trong(cho(khoa).getX(), cho(khoa).getZ(), x, z, cach);
	}

	private static int[] da(JsonArray a) {
		return new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
	}

	private static boolean daCham(BlockState s) {
		return s.is(Blocks.CHISELED_STONE_BRICKS) || s.is(Blocks.CHISELED_DEEPSLATE) || s.is(Blocks.CHISELED_SANDSTONE);
	}

	private static void phong(Mob m, double them) {
		var a = m.getAttribute(Attributes.MAX_HEALTH);
		if (a != null) {
			float tl = m.getHealth() / m.getMaxHealth();
			a.addPermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("thapdem", "canh_den"), them, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			m.setHealth(m.getMaxHealth() * tl);
		}
		m.addTag("dq2.canhden");
		m.setCustomName(Component.literal("Lính Canh Đền").withStyle(ChatFormatting.GOLD));
	}

	/** Số tế phẩm nhận thêm khi đã có da, cần can và người cầm co. */
	static int nhan(int da, int can, int co) {
		return Math.max(0, Math.min(co, can - da));
	}

	static boolean du(int[] da, int[] can) {
		return da[0] >= can[0] && da[1] >= can[1] && da[2] >= can[2];
	}

	static String tienDo(int[] da, int[] can) {
		return "Còn thiếu: " + Math.max(0, can[0] - da[0]) + " bánh mì, " + Math.max(0, can[1] - da[1]) + " thỏi vàng, " + Math.max(0, can[2] - da[2]) + " thạch anh tím.";
	}

	static boolean trong(int x1, int z1, int x2, int z2, double r) {
		double dx = x1 - (double) x2, dz = z1 - (double) z2;
		return dx * dx + dz * dz <= r * r;
	}

	/** Phúc theo vùng đất quanh đền: mã hiệu ứng của game và tên gọi. */
	static String[] phuc(String vung) {
		return switch (vung) {
			case "long_dat", "co_may" -> new String[] {"haste", "Đào Nhanh"};
			case "bai_trieu", "bien_sau" -> new String[] {"water_breathing", "Thở Dưới Nước"};
			case "nether" -> new String[] {"fire_resistance", "Chịu Lửa"};
			case "nui_bang", "bau_troi", "the_end" -> new String[] {"slow_falling", "Rơi Chậm"};
			case "nghia_dia" -> new String[] {"night_vision", "Nhìn Đêm"};
			default -> new String[] {"speed", "Chạy Nhanh"};
		};
	}

	/** Quái của hệ khác (boss, raid, máy, thú, trận) thì không đụng. */
	static boolean thuong(Collection<String> the) {
		return the.stream().noneMatch(t -> t.startsWith("dqboss") || t.startsWith("dqraid") || t.startsWith("dqmay") || t.startsWith("dqkhu")
			|| t.startsWith("dq2.thu") || t.startsWith("dq2raid") || t.startsWith("dq2.boss") || t.startsWith("dq2.giu"));
	}
}
