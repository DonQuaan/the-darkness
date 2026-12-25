package dqtoiuu;

/** Gắn vào LivingEntity: tick gần nhất đã xét con này có đeo bùa bị nguyền không, và kết quả. */
public interface NhoBua {
	long dqtoiuu$buaTick();

	boolean dqtoiuu$coBua();

	void dqtoiuu$datBua(long tick, boolean co);
}
