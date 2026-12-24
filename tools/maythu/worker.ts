import { DurableObject } from "cloudflare:workers";

/** Máy thử dùng một lần: chạy lệnh và chép file vào container. Chỉ người có khoá THU_KEY gọi được. */
interface EnvThu { HOP: DurableObjectNamespace<Hop>; THU_KEY: string }

const TEN = /^h[1-7]$/; // tối đa 7 máy cùng lúc để không vượt ngân sách
const LOAI = ["standard-1", "standard-2", "standard-3", "standard-4"] as const;
const RANH_MS = 20 * 60_000; // không ai gọi 20 phút thì tự tắt, khỏi tốn tiền

async function dungKhoa(req: Request, env: EnvThu): Promise<boolean> {
	const enc = new TextEncoder(), cho = req.headers.get("x-thu-key") ?? "";
	if (!env.THU_KEY || !cho) return false;
	const [a, b] = await Promise.all([cho, env.THU_KEY].map((x) => crypto.subtle.digest("SHA-256", enc.encode(x))));
	return (crypto.subtle as unknown as { timingSafeEqual(a: ArrayBuffer, b: ArrayBuffer): boolean }).timingSafeEqual(a, b);
}
const j = (o: unknown, status = 200) => Response.json(o, { status });

export default {
	async fetch(req: Request, env: EnvThu): Promise<Response> {
		if (!(await dungKhoa(req, env))) return j({ loi: "sai khoá" }, 401);
		const ten = new URL(req.url).pathname.split("/")[1];
		return TEN.test(ten) ? env.HOP.getByName(ten).fetch(req) : j({ loi: "tên máy là h1..h7" }, 400);
	},
} satisfies ExportedHandler<EnvThu>;

export class Hop extends DurableObject<EnvThu> {
	private dang = 0; // số lệnh đang chạy

	async alarm(): Promise<void> {
		const c = this.ctx.container!;
		if (!c.running) return;
		const cuoi = (await this.ctx.storage.get<number>("cuoi")) ?? 0, han = (await this.ctx.storage.get<number>("han")) ?? 0;
		if (Date.now() > han || (this.dang === 0 && Date.now() - cuoi > RANH_MS)) await c.destroy();
		else await this.ctx.storage.setAlarm(Date.now() + 60_000);
	}

	async fetch(req: Request): Promise<Response> {
		const url = new URL(req.url), viec = url.pathname.split("/")[2] ?? "", c = this.ctx.container!;
		await this.ctx.storage.put("cuoi", Date.now());
		if (viec === "xem") return j({ chay: c.running, dang: this.dang, batLuc: await this.ctx.storage.get("bat"), han: await this.ctx.storage.get("han"), loai: await this.ctx.storage.get("loai") });
		if (req.method === "POST" && viec === "tat") {
			if (c.running) await c.destroy();
			return j({ chay: false });
		}
		if (req.method === "POST" && viec === "bat") {
			const loai = LOAI.find((x) => x === url.searchParams.get("loai")) ?? "standard-3";
			const gio = Math.min(6, Math.max(0.25, Number(url.searchParams.get("gio")) || 3));
			if (!c.running) {
				c.start({ image: c.images.base, entrypoint: ["sleep", "infinity"], enableInternet: true, instance: loai } as ContainerStartupOptions);
				await c.setInactivityTimeout(RANH_MS + 60_000);
				const now = Date.now();
				await this.ctx.storage.put({ bat: now, han: now + gio * 3_600_000, loai });
				await this.ctx.storage.setAlarm(now + 60_000);
				this.ctx.waitUntil(c.monitor().catch(() => null));
			}
			return j({ chay: true, loai });
		}
		if (!c.running) return j({ loi: "máy chưa bật" }, 409);
		if (viec === "cong") { // /h1/cong/8081/duong/dan -> cổng 8081 trong container
			const m = /^\/\w+\/cong\/(\d{2,5})(\/.*)?$/.exec(url.pathname);
			if (!m) return j({ loi: "cổng không hợp lệ" }, 400);
			const dau = new Headers(req.headers); dau.delete("x-thu-key");
			return c.getTcpPort(Number(m[1])).fetch(new Request("http://container" + (m[2] ?? "/") + url.search, { method: req.method, headers: dau, body: req.body }));
		}
		const p = url.searchParams.get("p") ?? "";
		if (viec === "tep" && !/^\/[\w./ +-]{1,240}$/.test(p)) return j({ loi: "đường dẫn không hợp lệ" }, 400);
		this.dang++;
		const xong = () => { this.dang--; void this.ctx.storage.put("cuoi", Date.now()); };
		try {
			if (req.method === "PUT" && viec === "tep") {
				const t = await c.exec(["sh", "-c", 'mkdir -p "$(dirname "$1")" && cat > "$1" && wc -c < "$1"', "_", p], { stdin: req.body ?? undefined, stdout: "pipe", stderr: "combined" });
				const o = await t.output();
				xong();
				return j({ ma: o.exitCode, ra: new TextDecoder().decode(o.stdout).trim() }, o.exitCode ? 500 : 200);
			}
			const lenh = viec === "tep" ? ["cat", p] : viec === "chay" && req.method === "POST" ? ["bash", "-c", await req.text()] : null;
			if (!lenh) { xong(); return j({ loi: "không có việc này" }, 404); }
			const giay = Math.min(1800, Number(url.searchParams.get("giay")) || 600);
			const t = await c.exec(lenh, { stdout: "pipe", stderr: viec === "tep" ? "ignore" : "combined", signal: AbortSignal.timeout(giay * 1000) });
			const { readable, writable } = new TransformStream();
			this.ctx.waitUntil((async () => {
				try {
					await t.stdout!.pipeTo(writable, { preventClose: true });
					if (viec === "chay") { const w = writable.getWriter(); await w.write(new TextEncoder().encode(`\n[ma ${await t.exitCode}]\n`)); await w.close(); } else await writable.close();
				} catch { await writable.abort().catch(() => null); } finally { xong(); }
			})());
			return new Response(readable, { headers: { "content-type": "application/octet-stream" } });
		} catch (e) {
			xong();
			return j({ loi: String(e) }, 500);
		}
	}
}
