package dqtoiuu.mixin;

import dqtoiuu.CoThe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.arguments.selector.options.EntitySelectorOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(EntitySelectorOptions.class)
abstract class EntitySelectorOptionsMixin {
	@ModifyVariable(method = "register", at = @At("HEAD"), argsOnly = true)
	private static EntitySelectorOptions.Modifier dqtoiuu$ghiThe(EntitySelectorOptions.Modifier goc, @Local(argsOnly = true) String ten) {
		boolean loai = ten.equals("type"); // chỉ ghi type=#nhãn; type=loài đã có chỉ mục riêng
		if (!loai && !ten.equals("tag")) return goc;
		return p -> {
			int dau = p.getReader().getCursor();
			goc.handle(p);
			String t = p.getReader().getString().substring(dau, p.getReader().getCursor()).strip();
			if (t.isEmpty() || t.startsWith("!") || loai != t.startsWith("#")) return;
			List<String> ds = new ArrayList<>(((CoThe) p).dqtoiuu$the());
			ds.add(t);
			((CoThe) p).dqtoiuu$datThe(ds);
		};
	}
}
