package dqtoiuu.mixin;

import dqtoiuu.KhoKhuon;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.levelgen.structure.templatesystem.loader.ResourceManagerTemplateSource;
import net.minecraft.world.level.levelgen.structure.templatesystem.loader.TemplateSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(StructureTemplateManager.class)
abstract class KhuonNguonMixin implements KhoKhuon.Nguon {
	@Shadow @Final private ResourceManagerTemplateSource resourceManagerSource;

	@Override
	public TemplateSource dqtoiuu$nguon() {
		return resourceManagerSource;
	}
}
