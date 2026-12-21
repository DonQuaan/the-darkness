import { DurableObject } from "cloudflare:workers";
import { PANEL_HTML } from "./panel";

interface Env {
	MC: DurableObjectNamespace<McServer>;
	ADMIN_KEY: string; // secret: khóa bật/tắt server
	PLAYIT_SECRET?: string; // secret: khóa agent playit.gg
	INSTANCE: string;
	MEMORY: string;
	IDLE_MINUTES: string;
	WHITELIST: string;
	OPS: string;
	PUBLIC_ADDRESS: string;
	WORLD: R2Bucket; // bản lưu thế giới (dùng lại được qua mọi lần cập nhật image)
}

const PART_BYTES = 8 * 1024 * 1024; // R2 multipart: mọi phần (trừ phần cuối) phải bằng nhau
const KEEP_BACKUPS = 5;

const METRICS_PORT = 8080;
const TICK_MS = 30_000; // chu kỳ kiểm tra
const KEEPALIVE_MS = 5 * 60_000; // an toàn: DO im lặng 5 phút thì container tự tắt
const SNAPSHOT_EVERY_MS = 15 * 60_000; // lưu định kỳ khi có người chơi
const STARTUP_GRACE_MS = 15 * 60_000; // quá 15 phút chưa lên thì hủy để khỏi tốn tiền

export default {
	async fetch(request: Request, env: Env): Promise<Response> {
		return env.MC.getByName("main").fetch(request);
	},
} satisfies ExportedHandler<Env>;

export class McServer extends DurableObject<Env> {
	private busy = false;

	constructor(ctx: DurableObjectState, env: Env) {
		super(ctx, env);
		const c = ctx.container;
		if (c?.running) {
			void ctx.blockConcurrencyWhile(() => c.setInactivityTimeout(KEEPALIVE_MS));
		}
	}

	// ---------- HTTP ----------
	async fetch(request: Request): Promise<Response> {
		const url = new URL(request.url);
		if (request.method === "GET" && url.pathname === "/") {
			return new Response(PANEL_HTML, {
				headers: {
					"content-type": "text/html; charset=utf-8",
					"cache-control": "no-store",
					"content-security-policy": "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; frame-ancestors 'none'",
				},
			});
		}
		if (request.method === "GET" && url.pathname === "/api/status") {
			return json(await this.status());
		}
		if (["/api/log", "/api/players", "/api/cmd"].includes(url.pathname)) {
			if (!(await this.authorized(request))) return json({ error: "sai khóa" }, 401);
			try {
				return await this.admin(request, url.pathname);
			} catch (e) {
				return json({ error: String(e instanceof Error ? e.message : e) }, 500);
			}
		}
		if (request.method === "POST" && ["/api/start", "/api/stop", "/api/save"].includes(url.pathname)) {
			if (!(await this.authorized(request))) return json({ error: "sai khóa" }, 401);
			if (this.busy) return json({ error: "đang xử lý, thử lại sau vài giây" }, 409);
			this.busy = true;
			try {
				if (url.pathname === "/api/start") await this.start();
				else if (url.pathname === "/api/stop") await this.shutdown("manual");
				else await this.snapshot();
			} catch (e) {
				return json({ error: String(e instanceof Error ? e.message : e) }, 500);
			} finally {
				this.busy = false;
			}
			return json(await this.status());
		}
		return json({ error: "không tìm thấy" }, 404);
	}

	// ---------- Quản trị: nhật ký, lệnh, thành viên ----------
	private async read(cmd: string[]): Promise<string> {
		const c = this.ctx.container;
		if (!c?.running) throw new Error("server chưa chạy");
		const p = await c.exec(cmd, { stdout: "pipe", stderr: "combined", signal: AbortSignal.timeout(30_000) });
		return new TextDecoder().decode((await p.output()).stdout);
	}

	private async admin(request: Request, path: string): Promise<Response> {
		if (path === "/api/log") {
			return json({ log: await this.read(["sh", "-c", "tail -n 250 /data/logs/latest.log 2>/dev/null"]) });
		}
		if (path === "/api/cmd") {
			if (request.method !== "POST") return json({ error: "chỉ POST" }, 405);
			const body = (await request.json().catch(() => null)) as { cmd?: unknown } | null;
			const cmd = typeof body?.cmd === "string" ? body.cmd.trim() : "";
			// lệnh đi thẳng vào rcon-cli dưới dạng một tham số, không qua shell
			if (!cmd || cmd.length > 300 || /[\x00-\x1f]/.test(cmd) || cmd.startsWith("-")) return json({ error: "lệnh không hợp lệ" }, 400);
			if (cmd === "stop" || cmd.startsWith("stop ")) return json({ error: "dùng nút Tắt để lưu thế giới trước" }, 400);
			console.log("lệnh quản trị:", cmd);
			return json({ output: (await this.read(["rcon-cli", cmd])).replace(/\x1b\[[0-9;]*m|§./g, "") });
		}
		const [files, list] = await Promise.all([
			this.read(["sh", "-c", 'cd /data; for f in usercache ops banned-players; do cat $f.json 2>/dev/null || echo "[]"; printf "\\036"; done']),
			this.read(["rcon-cli", "list"]),
		]);
		const names = (t: string | undefined): string[] => {
			try {
				return (JSON.parse(t || "[]") as { name?: string }[]).map((e) => e.name ?? "").filter((n) => /^\w{1,16}$/.test(n));
			} catch {
				return [];
			}
		};
		const [known, ops, banned] = files.split("\x1e");
		const online = (list.split(":")[1] ?? "").split(",").map((n) => n.trim()).filter((n) => /^\w{1,16}$/.test(n));
		return json({ known: names(known), ops: names(ops), banned: names(banned), online });
	}

	private async authorized(request: Request): Promise<boolean> {
		const given = request.headers.get("x-admin-key") ?? "";
		const expected = this.env.ADMIN_KEY ?? "";
		if (!expected) return false;
		const enc = new TextEncoder();
		const [a, b] = await Promise.all([
			crypto.subtle.digest("SHA-256", enc.encode(given)),
			crypto.subtle.digest("SHA-256", enc.encode(expected)),
		]);
		// timingSafeEqual có ở runtime Workers nhưng chưa có trong bộ type
		return (crypto.subtle as unknown as { timingSafeEqual(a: ArrayBuffer, b: ArrayBuffer): boolean }).timingSafeEqual(a, b);
	}

	// ---------- Trạng thái ----------
	private async metrics(): Promise<{ healthy: boolean; players: number } | null> {
		const c = this.ctx.container;
		if (!c?.running) return null;
		try {
			const r = await c.getTcpPort(METRICS_PORT).fetch("http://container/metrics", {
				signal: AbortSignal.timeout(2000),
			});
			const t = await r.text();
			const players = Number(/minecraft_status_players_online_count\{[^}]*\}\s+(\d+)/.exec(t)?.[1] ?? NaN);
			const healthy = /minecraft_status_healthy\{[^}]*\}\s+1/.test(t);
			return { healthy, players: Number.isNaN(players) ? 0 : players };
		} catch {
			return null;
		}
	}

	private async status() {
		const c = this.ctx.container;
		const running = !!c?.running;
		const m = await this.metrics();
		const startedAt = (await this.ctx.storage.get<number>("startedAt")) ?? null;
		return {
			running,
			ready: !!m?.healthy,
			players: m?.players ?? 0,
			startedAt: running ? startedAt : null,
			hasSave: !!(await this.ctx.storage.get("backupKey2")),
			lastSaveAt: (await this.ctx.storage.get<number>("lastSnapshotAt")) ?? null,
			address: this.env.PUBLIC_ADDRESS || null,
		};
	}

	// ---------- Vòng đời ----------
	private async start(): Promise<void> {
		const c = this.ctx.container!;
		if (c.running) return;
		const env: Record<string, string> = {
			MEMORY: this.env.MEMORY,
			INIT_MEMORY: this.env.MEMORY,
			WAIT_RESTORE: "1",
		};
		if (this.env.PLAYIT_SECRET) env.PLAYIT_SECRET = this.env.PLAYIT_SECRET;
		if (this.env.WHITELIST) env.WHITELIST = this.env.WHITELIST;
		if (this.env.OPS) env.OPS = this.env.OPS;

		c.start({
			image: c.images.base,
			entrypoint: ["/opt/entry.sh"],
			enableInternet: true, // cần để playit.gg mở đường ra ngoài
			instance: this.env.INSTANCE as "standard-3", // tên gói đọc từ wrangler.jsonc vars
			env,
		} as ContainerStartupOptions);
		await c.setInactivityTimeout(KEEPALIVE_MS);
		const now = Date.now();
		await this.ctx.storage.put({ startedAt: now, lastActive: now, lastSnapshotAt: now, restored: false });
		await this.ctx.storage.setAlarm(now + TICK_MS);
		this.ctx.waitUntil(
			c.monitor().catch((e: unknown) => console.error("container lỗi:", e)),
		);
		try {
			await this.restore();
			await this.ctx.storage.put("restored", true);
		} catch (e) {
			// Không cho server chạy với thế giới cũ rồi ghi đè bản lưu mới hơn
			await c.destroy("restore-failed");
			await this.ctx.storage.deleteAlarm();
			throw e;
		}
	}

	/** Chạy lệnh trong container, thử lại khi container còn đang được cấp phát. */
	private async execReady(cmd: string[]): Promise<void> {
		const c = this.ctx.container!;
		for (let i = 0; ; i++) {
			try {
				const p = await c.exec(cmd, { stdout: "ignore", stderr: "ignore" });
				if ((await p.exitCode) !== 0) throw new Error("lệnh thất bại: " + cmd[0]);
				return;
			} catch (e) {
				if (i >= 30) throw e;
				await scheduler.wait(2000);
			}
		}
	}

	private async restore(): Promise<void> {
		const c = this.ctx.container!;
		await this.execReady(["mkdir", "-p", "/data"]);
		const key = await this.ctx.storage.get<string>("backupKey2");
		if (key) {
			const obj = await this.env.WORLD.get(key);
			if (!obj) throw new Error("không thấy bản lưu " + key);
			const p = await c.exec(["tar", "-xzf", "-", "-C", "/data"], {
				stdin: "pipe",
				stdout: "ignore",
				stderr: "ignore",
			});
			await obj.body.pipeTo(p.stdin!);
			if ((await p.exitCode) !== 0) throw new Error("giải nén bản lưu thất bại");
		}
		await this.execReady(["touch", "/tmp/restore-done"]);
	}

	private async rcon(args: string[]): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) return;
		try {
			const p = await c.exec(["rcon-cli", ...args], {
				stdout: "ignore",
				stderr: "ignore",
				signal: AbortSignal.timeout(60_000),
			});
			await p.exitCode;
		} catch (e) {
			console.error("rcon lỗi:", args.join(" "), e);
		}
	}

	/** Lưu thế giới lên R2: tắt autosave → flush → tar → tải lên → bật lại. */
	private async snapshot(): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) throw new Error("server chưa chạy");
		if (!(await this.metrics())?.healthy) throw new Error("server đang khởi động, chưa lưu được");
		await this.rcon(["save-off"]);
		try {
			await this.rcon(["save-all", "flush"]);
			const key = `world/${new Date().toISOString().replace(/[:.]/g, "-")}.tar.gz`;
			const p = await c.exec(
				["nice", "-n", "15", "sh", "-c", "cd /data && tar -czf - world $(ls ops.json whitelist.json banned-players.json banned-ips.json usercache.json 2>/dev/null)"],
				{ stdout: "pipe", stderr: "ignore" },
			);
			await this.upload(key, p.stdout!, p.exitCode);
			await this.ctx.storage.put({ backupKey2: key, lastSnapshotAt: Date.now() });
			const old = (await this.env.WORLD.list({ prefix: "world/" })).objects.map((o) => o.key).sort();
			if (old.length > KEEP_BACKUPS) await this.env.WORLD.delete(old.slice(0, -KEEP_BACKUPS));
		} finally {
			await this.rcon(["save-on"]);
		}
	}

	private async upload(key: string, body: ReadableStream, exit: Promise<number>): Promise<void> {
		const up = await this.env.WORLD.createMultipartUpload(key);
		try {
			const parts: R2UploadedPart[] = [];
			const buf = new Uint8Array(PART_BYTES);
			let used = 0;
			const reader = body.getReader();
			for (;;) {
				const { done, value } = await reader.read();
				if (done) break;
				for (let off = 0; off < value.length; ) {
					const n = Math.min(PART_BYTES - used, value.length - off);
					buf.set(value.subarray(off, off + n), used);
					used += n;
					off += n;
					if (used === PART_BYTES) {
						parts.push(await up.uploadPart(parts.length + 1, buf));
						used = 0;
					}
				}
			}
			if (used > 0 || parts.length === 0) parts.push(await up.uploadPart(parts.length + 1, buf.slice(0, used)));
			if ((await exit) !== 0) throw new Error("nén thế giới thất bại, giữ bản lưu cũ");
			await up.complete(parts);
		} catch (e) {
			await up.abort();
			throw e;
		}
	}

	private async shutdown(reason: string): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) return;
		console.log("tắt server:", reason);
		// Chưa lên hẳn thì chưa ai chơi: hủy luôn, giữ nguyên bản lưu cũ
		if ((await this.metrics())?.healthy) {
			await this.rcon(["say", "Server sap tat de luu the gioi."]);
			await this.snapshot(); // lỗi lưu → ném ra, KHÔNG destroy để tránh mất thế giới
		}
		await c.destroy("shutdown:" + reason);
		await this.ctx.storage.deleteAlarm();
	}

	async alarm(): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) return;
		await c.setInactivityTimeout(KEEPALIVE_MS);
		if (this.busy) {
			await this.ctx.storage.setAlarm(Date.now() + TICK_MS);
			return;
		}
		this.busy = true;
		try {
			const now = Date.now();
			const m = await this.metrics();
			const startedAt = (await this.ctx.storage.get<number>("startedAt")) ?? now;
			if (!m?.healthy) {
				if (now - startedAt > STARTUP_GRACE_MS) {
					console.error("server không lên sau 15 phút, hủy container");
					await c.destroy("startup-timeout");
					return;
				}
			} else {
				if (m.players > 0) await this.ctx.storage.put("lastActive", now);
				const lastActive = (await this.ctx.storage.get<number>("lastActive")) ?? now;
				const idleMs = Number(this.env.IDLE_MINUTES || 20) * 60_000;
				if (now - lastActive > idleMs) {
					await this.shutdown("idle");
					return;
				}
				const lastSnap = (await this.ctx.storage.get<number>("lastSnapshotAt")) ?? 0;
				if (m.players > 0 && now - lastSnap > SNAPSHOT_EVERY_MS) await this.snapshot();
			}
		} catch (e) {
			console.error("alarm lỗi:", e);
		} finally {
			this.busy = false;
		}
		if (c.running) await this.ctx.storage.setAlarm(Date.now() + TICK_MS);
	}
}

function json(body: unknown, status = 200): Response {
	return new Response(JSON.stringify(body), {
		status,
		headers: { "content-type": "application/json", "cache-control": "no-store" },
	});
}

