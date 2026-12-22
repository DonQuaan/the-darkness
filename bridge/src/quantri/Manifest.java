package quantri;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Mục lục một bản lưu: mỗi tệp gồm các khối 64 KB, mỗi khối nằm ở một chỗ trong một gói.
 * Bản lưu sau dùng lại khối của bản trước nên chỉ phải tải lên phần đổi. Dạng chữ (gzip):
 * P tên cỡ | F đường-dẫn-cuối-dòng: cỡ mtime | B mã-băm gói vị-trí cỡ-nén cỡ-thật
 */
final class Manifest {
	/** Mục lục bản lưu gần nhất, nằm cạnh thư mục world. */
	static final String LAST = ".quantri-muc-luc.gz";
	static final int BLOCK = 64 * 1024;

	record Block(String hash, int pack, long off, int packed, int len) {}

	record Pack(String name, long size) {}

	static final class FileEntry {
		long size;
		long mtime;
		final List<Block> blocks = new ArrayList<>();
	}

	final List<Pack> packs = new ArrayList<>();
	final TreeMap<String, FileEntry> files = new TreeMap<>();

	static String hash(byte[] b, int len) {
		try {
			MessageDigest d = MessageDigest.getInstance("SHA-256");
			d.update(b, 0, len);
			return HexFormat.of().formatHex(d.digest(), 0, 16);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	byte[] encode() throws IOException {
		ByteArrayOutputStream b = new ByteArrayOutputStream();
		try (var w = new OutputStreamWriter(new GZIPOutputStream(b), StandardCharsets.UTF_8)) {
			w.write("quantri 1\n");
			for (Pack p : packs) w.write("P " + p.name + " " + p.size + "\n");
			for (var e : files.entrySet()) {
				FileEntry f = e.getValue();
				w.write("F " + f.size + " " + f.mtime + " " + e.getKey() + "\n");
				for (Block k : f.blocks) w.write("B " + k.hash + " " + k.pack + " " + k.off + " " + k.packed + " " + k.len + "\n");
			}
			w.write("END\n");
		}
		return b.toByteArray();
	}

	static Manifest decode(byte[] gz) throws IOException {
		Manifest m = new Manifest();
		try (var r = new BufferedReader(new InputStreamReader(new GZIPInputStream(new ByteArrayInputStream(gz)), StandardCharsets.UTF_8))) {
			if (!"quantri 1".equals(r.readLine())) throw new IOException("mục lục lạ");
			FileEntry f = null;
			for (String l; (l = r.readLine()) != null; ) {
				if (l.equals("END")) return m;
				if (l.startsWith("B ")) {
					String[] a = l.split(" ");
					if (f == null) throw new IOException("mục lục hỏng");
					f.blocks.add(new Block(a[1], Integer.parseInt(a[2]), Long.parseLong(a[3]), Integer.parseInt(a[4]), Integer.parseInt(a[5])));
				} else if (l.startsWith("F ")) {
					String[] a = l.split(" ", 4);
					f = new FileEntry();
					f.size = Long.parseLong(a[1]);
					f.mtime = Long.parseLong(a[2]);
					m.files.put(a[3], f);
				} else if (l.startsWith("P ")) {
					String[] a = l.split(" ");
					m.packs.add(new Pack(a[1], Long.parseLong(a[2])));
				}
			}
		}
		throw new IOException("mục lục bị cụt");
	}
}
