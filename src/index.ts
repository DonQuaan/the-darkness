import { DurableObject } from "cloudflare:workers";
import PANEL_HTML from "./panel.html";

interface Env {
	MC: DurableObjectNamespace<McServer>;
	ADMIN_KEY: string; // secret: khóa bật/tắt server
	INSTANCE: string;
	MEMORY: string;
	IDLE_MINUTES: string;
	WHITELIST: string;
	OPS: string;
	PUBLIC_ADDRESS: string;
	WORLD: R2Bucket; // bản lưu thế giới (dùng lại được qua mọi lần cập nhật image)
}

const PART_BYTES = 8 * 1024 * 1024; // R2 multipart: mọi phần (trừ phần cuối) phải bằng nhau
const BACKUP_KEY = /^world\/[\w-]+\.tar\.gz$/;

// Cài đặt chỉnh từ trang quản trị; áp dụng ở lần bật kế tiếp
const DEFAULTS = {
	autosave: true, autosaveMinutes: 10, idleMinutes: 20,
	difficulty: "easy", maxPlayers: 10, viewDistance: 8, simulationDistance: 6,
	motd: "Server ban be", whitelist: false,
	gamemode: "survival", forceGamemode: false, allowFlight: true, spawnProtection: 0,
	playerIdleTimeout: 0, entityRange: 100, compression: 256, hideOnlinePlayers: false,
	keepBackups: 12, announce: "", announceMinutes: 30,
};
type Settings = typeof DEFAULTS;

function cleanSettings(input: unknown, base: Settings): Settings {
	const v = (input ?? {}) as Record<string, unknown>;
	const int = (x: unknown, lo: number, hi: number, d: number) =>
		Number.isInteger(x) && (x as number) >= lo && (x as number) <= hi ? (x as number) : d;
	const bool = (x: unknown, d: boolean) => (typeof x === "boolean" ? x : d);
	const pick = (x: unknown, list: string[], d: string) => (list.includes(x as string) ? (x as string) : d);
	const text = (x: unknown, max: number, d: string) =>
		typeof x === "string" ? x.replace(/[\x00-\x1f]/g, " ").trim().slice(0, max) : d;
	return {
		autosave: bool(v.autosave, base.autosave),
		autosaveMinutes: int(v.autosaveMinutes, 5, 120, base.autosaveMinutes),
		idleMinutes: int(v.idleMinutes, 5, 720, base.idleMinutes),
		difficulty: pick(v.difficulty, ["peaceful", "easy", "normal", "hard"], base.difficulty),
		maxPlayers: int(v.maxPlayers, 1, 20, base.maxPlayers),
		viewDistance: int(v.viewDistance, 4, 16, base.viewDistance),
		simulationDistance: int(v.simulationDistance, 4, 12, base.simulationDistance),
		motd: text(v.motd, 59, base.motd),
		whitelist: bool(v.whitelist, base.whitelist),
		gamemode: pick(v.gamemode, ["survival", "creative", "adventure", "spectator"], base.gamemode),
		forceGamemode: bool(v.forceGamemode, base.forceGamemode),
		allowFlight: bool(v.allowFlight, base.allowFlight),
		spawnProtection: int(v.spawnProtection, 0, 64, base.spawnProtection),
		playerIdleTimeout: int(v.playerIdleTimeout, 0, 240, base.playerIdleTimeout),
		entityRange: int(v.entityRange, 50, 200, base.entityRange),
		compression: int(v.compression, -1, 4096, base.compression),
		hideOnlinePlayers: bool(v.hideOnlinePlayers, base.hideOnlinePlayers),
		keepBackups: int(v.keepBackups, 2, 40, base.keepBackups),
		announce: text(v.announce, 200, base.announce),
		announceMinutes: int(v.announceMinutes, 5, 240, base.announceMinutes),
	};
}

const BRIDGE_PORT = 8081; // mod quantri trong server
const GAME_PORT = 25565;
const MAX_TUNNELS = 60;
const HISTORY = 200;
const ADMIN_PATHS = ["log", "logfile", "members", "member", "cmd", "check", "history", "stats", "rules", "mods", "settings", "backups"].map((n) => "/api/" + n);
const METRICS_PORT = 8080;
const TICK_MS = 30_000; // chu kỳ kiểm tra
const KEEPALIVE_MS = 5 * 60_000; // an toàn: DO im lặng 5 phút thì container tự tắt
const STARTUP_GRACE_MS = 15 * 60_000; // quá 15 phút chưa lên thì hủy để khỏi tốn tiền

export default {
	async fetch(request: Request, env: Env): Promise<Response> {
		return env.MC.getByName("main").fetch(request);
	},
} satisfies ExportedHandler<Env>;

export class McServer extends DurableObject<Env> {
	private busy = false;
	private tunnels = 0;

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
		if (url.pathname === "/play") return this.play(request);
		if (request.method === "GET" && url.pathname === "/api/status") {
			return json(await this.status());
		}
		if (ADMIN_PATHS.includes(url.pathname)) {
			if (!(await this.authorized(request))) return json({ error: "sai khóa" }, 401);
			try {
				return await this.admin(request, url.pathname);
			} catch (e) {
				return json({ error: String(e instanceof Error ? e.message : e) }, 500);
			}
		}
		if (request.method === "POST" && ["/api/start", "/api/stop", "/api/save", "/api/restart"].includes(url.pathname)) {
			if (!(await this.authorized(request))) return json({ error: "sai khóa" }, 401);
			if (this.busy) return json({ error: "đang xử lý, thử lại sau vài giây" }, 409);
			this.busy = true;
			try {
				if (url.pathname === "/api/start") await this.start();
				else if (url.pathname === "/api/stop") await this.shutdown("manual");
				else if (url.pathname === "/api/restart") {
					await this.shutdown("restart");
					await scheduler.wait(3000);
					await this.start();
				} else await this.snapshot();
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

	/** Gọi mod quản trị trong server (HTTP nội bộ, không mở ra Internet). */
	private async bridge<T = unknown>(path: string, body: unknown = {}, timeout = 25_000): Promise<T> {
		const c = this.ctx.container;
		if (!c?.running) throw new Error("server chưa chạy");
		const token = (await this.ctx.storage.get<string>("bridgeToken")) ?? "";
		let r: Response;
		try {
			r = await c.getTcpPort(BRIDGE_PORT).fetch("http://container" + path, {
				method: "POST",
				headers: { "x-bridge-token": token, "content-type": "application/json" },
				body: JSON.stringify(body),
				signal: AbortSignal.timeout(timeout),
			});
		} catch {
			throw new Error("server đang khởi động, thử lại sau vài giây");
		}
		const out = (await r.json()) as T & { error?: string };
		if (!r.ok) throw new Error(out.error ?? "lỗi mod quản trị");
		return out;
	}

	/** Lấy từ server nếu đang chạy, nếu không thì trả bản nhớ gần nhất. */
	private async remembered(path: string): Promise<Response> {
		try {
			const data = await this.bridge(path);
			await this.ctx.storage.put("cache:" + path, data);
			return json({ live: true, data });
		} catch (e) {
			const data = await this.ctx.storage.get("cache:" + path);
			if (data === undefined) throw e;
			return json({ live: false, data });
		}
	}

	private async admin(request: Request, path: string): Promise<Response> {
		const url = new URL(request.url);
		const body = request.method === "POST" && path !== "/api/backups" && path !== "/api/settings"
			? ((await request.json().catch(() => null)) as Record<string, unknown> | null)
			: null;
		const cmd = typeof body?.cmd === "string" ? body.cmd.replace(/^[\s/]+/, "") : "";
		switch (path) {
			case "/api/log": {
				const from = Number(url.searchParams.get("from") ?? -1);
				try {
					return json(await this.bridge("/log", { from: Number.isSafeInteger(from) ? from : -1, wait: from >= 0 ? 10_000 : 0 }));
				} catch {
					// mod chưa lên (đang khởi động): đọc thẳng tệp
					return json({ text: await this.read(["sh", "-c", "tail -n 250 /data/logs/latest.log 2>/dev/null"]), next: -1, reset: true });
				}
			}
			case "/api/logfile":
				return new Response(await this.read(["cat", "/data/logs/latest.log"]), {
					headers: { "content-type": "text/plain; charset=utf-8", "cache-control": "no-store" },
				});
			case "/api/members": return this.remembered("/members");
			case "/api/rules": return this.remembered("/rules");
			case "/api/mods": return this.remembered("/mods");
			case "/api/member": return json(await this.bridge("/member", { id: url.searchParams.get("id") ?? "" }));
			case "/api/stats": {
				const [m, sys] = await Promise.all([
					this.bridge<Record<string, unknown>>("/stats"),
					this.read(["sh", "-c", "cat /proc/loadavg; grep -E 'MemTotal|MemAvailable' /proc/meminfo"]),
				]);
				const mem = (n: string) => Number(new RegExp(n + ":\\s+(\\d+)").exec(sys)?.[1] ?? 0) / 1048576;
				return json({ ...m, load: Number(sys.split(" ")[0]), ramGB: +(mem("MemTotal") - mem("MemAvailable")).toFixed(1), ramTotalGB: +mem("MemTotal").toFixed(1), tunnels: this.tunnels });
			}
			case "/api/history": {
				if (request.method === "DELETE") await this.ctx.storage.delete("history");
				return json({ history: (await this.ctx.storage.get("history")) ?? [] });
			}
			case "/api/settings": {
				const current = await this.settings();
				if (request.method !== "POST") return json(current);
				const next = cleanSettings(await request.json().catch(() => null), current);
				await this.ctx.storage.put("settings", next);
				const live = [
					next.difficulty !== current.difficulty && "difficulty " + next.difficulty,
					next.gamemode !== current.gamemode && "defaultgamemode " + next.gamemode,
					next.whitelist !== current.whitelist && "whitelist " + (next.whitelist ? "on" : "off"),
					next.playerIdleTimeout !== current.playerIdleTimeout && "setidletimeout " + next.playerIdleTimeout,
				].filter((c): c is string => !!c);
				if (this.ctx.container?.running) for (const c of live) await this.bridge("/run", { cmd: c }).catch(() => null);
				return json(next);
			}
			case "/api/backups": return this.backups(request);
			case "/api/check":
				if (cmd.length > 2000) return json({ error: "lệnh quá dài" }, 400);
				return json(await this.bridge("/check", { cmd, cursor: Number.isInteger(body?.cursor) ? body?.cursor : -1 }));
		}
		// /api/cmd
		if (request.method !== "POST") return json({ error: "chỉ POST" }, 405);
		if (!cmd || cmd.length > 2000 || /[\x00-\x1f]/.test(cmd)) return json({ error: "lệnh không hợp lệ" }, 400);
		// "stop" tắt game mà không lưu lên R2
		if (/(^|\srun\s+)(minecraft:)?stop(\s|$)/.test(cmd)) return json({ error: "dùng nút Tắt để lưu thế giới trước" }, 400);
		const silent = body?.silent === true;
		const out = await this.bridge<{ ok: boolean; output: string }>("/run", { cmd, silent });
		if (!silent) {
			const old = (await this.ctx.storage.get<unknown[]>("history")) ?? [];
			await this.ctx.storage.put("history", [{ at: Date.now(), cmd: cmd.slice(0, 300), ok: out.ok }, ...old].slice(0, HISTORY));
		}
		return json(out);
	}

	// ---------- Đường vào game: WebSocket của mod "duongham" <-> cổng Minecraft trong container ----------
	private async play(request: Request): Promise<Response> {
		if (request.headers.get("upgrade")?.toLowerCase() !== "websocket") return json({ error: "cần websocket" }, 426);
		const c = this.ctx.container;
		if (!c?.running) return json({ error: "server đang tắt" }, 503);
		if (this.tunnels >= MAX_TUNNELS) return json({ error: "quá nhiều kết nối" }, 429);
		const socket = c.getTcpPort(GAME_PORT).connect("container:" + GAME_PORT);
		const [client, ws] = Object.values(new WebSocketPair()) as [WebSocket, WebSocket];
		ws.binaryType = "arraybuffer";
		ws.accept();
		this.tunnels++;
		const writer = socket.writable.getWriter();
		let open = true;
		const close = () => {
			if (!open) return;
			open = false;
			this.tunnels--;
			try { ws.close(1000); } catch { /* đã đóng */ }
			socket.close().catch(() => undefined);
		};
		ws.addEventListener("message", (e) => {
			if (e.data instanceof ArrayBuffer) writer.write(new Uint8Array(e.data)).catch(close);
			else close();
		});
		ws.addEventListener("close", close);
		ws.addEventListener("error", close);
		this.ctx.waitUntil((async () => {
			try {
				const reader = (socket.readable as ReadableStream<Uint8Array>).getReader();
				for (;;) {
					const { done, value } = await reader.read();
					if (done || !open) break;
					ws.send(value);
				}
			} catch { /* mất kết nối */ }
			close();
		})());
		return new Response(null, { status: 101, webSocket: client });
	}

	private async settings(): Promise<Settings> {
		return cleanSettings(await this.ctx.storage.get("settings"), DEFAULTS);
	}

	// ---------- Sao lưu ----------
	private async backups(request: Request): Promise<Response> {
		const url = new URL(request.url);
		const current = await this.ctx.storage.get<string>("backupKey2");
		if (request.method === "GET") {
			const key = url.searchParams.get("download");
			if (key) {
				const obj = BACKUP_KEY.test(key) ? await this.env.WORLD.get(key) : null;
				if (!obj) return json({ error: "không thấy bản lưu" }, 404);
				return new Response(obj.body, { headers: { "content-type": "application/gzip", "cache-control": "no-store" } });
			}
			const list = (await this.env.WORLD.list({ prefix: "world/" })).objects;
			return json({ current, backups: list.map((o) => ({ key: o.key, size: o.size, at: o.uploaded.getTime() })).reverse() });
		}
		const body = (await request.json().catch(() => null)) as { action?: string; key?: string } | null;
		const key = body?.key ?? "";
		if (!BACKUP_KEY.test(key) || !(await this.env.WORLD.head(key))) return json({ error: "không thấy bản lưu" }, 404);
		if (body?.action === "restore") {
			if (this.ctx.container?.running) return json({ error: "tắt server trước khi khôi phục" }, 409);
			await this.ctx.storage.put("backupKey2", key);
		} else if (body?.action === "delete") {
			if (key === current) return json({ error: "không xóa bản đang dùng" }, 409);
			await this.env.WORLD.delete(key);
		} else return json({ error: "thao tác không hợp lệ" }, 400);
		return json({ ok: true });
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
			lastSaveAt: (await this.ctx.storage.get<number>("savedAt")) ?? null,
			saving: this.busy,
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
			BRIDGE_TOKEN: crypto.randomUUID() + crypto.randomUUID(),
		};
		await this.ctx.storage.put("bridgeToken", env.BRIDGE_TOKEN);
		const set = await this.settings();
		Object.assign(env, {
			DIFFICULTY: set.difficulty,
			MAX_PLAYERS: String(set.maxPlayers),
			VIEW_DISTANCE: String(set.viewDistance),
			SIMULATION_DISTANCE: String(set.simulationDistance),
			MOTD: set.motd,
			ENABLE_WHITELIST: String(set.whitelist),
			ENFORCE_WHITELIST: String(set.whitelist),
			MODE: set.gamemode,
			FORCE_GAMEMODE: String(set.forceGamemode),
			ALLOW_FLIGHT: String(set.allowFlight),
			SPAWN_PROTECTION: String(set.spawnProtection),
			PLAYER_IDLE_TIMEOUT: String(set.playerIdleTimeout),
			ENTITY_BROADCAST_RANGE_PERCENTAGE: String(set.entityRange),
			NETWORK_COMPRESSION_THRESHOLD: String(set.compression),
			HIDE_ONLINE_PLAYERS: String(set.hideOnlinePlayers),
		});
		if (this.env.WHITELIST) env.WHITELIST = this.env.WHITELIST;
		if (this.env.OPS) env.OPS = this.env.OPS;

		c.start({
			image: c.images.base,
			entrypoint: ["/opt/entry.sh"],
			enableInternet: true, // itzg tra phiên bản lúc khởi động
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
			await this.ctx.storage.put({ backupKey2: key, lastSnapshotAt: Date.now(), savedAt: Date.now() });
			const keep = (await this.settings()).keepBackups;
			const old = (await this.env.WORLD.list({ prefix: "world/" })).objects.map((o) => o.key).filter((k) => k !== key).sort();
			if (old.length >= keep) await this.env.WORLD.delete(old.slice(0, old.length - keep + 1));
			await this.remembered("/members").catch(() => null); // để xem được thành viên cả khi server tắt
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
				const set = await this.settings();
				const idleMs = set.idleMinutes * 60_000;
				if (now - lastActive > idleMs) {
					await this.shutdown("idle");
					return;
				}
				const lastSnap = (await this.ctx.storage.get<number>("lastSnapshotAt")) ?? 0;
				if (set.autosave && m.players > 0 && now - lastSnap > set.autosaveMinutes * 60_000) await this.snapshot();
				const lastSay = (await this.ctx.storage.get<number>("lastAnnounce")) ?? 0;
				if (set.announce && m.players > 0 && now - lastSay > set.announceMinutes * 60_000) {
					await this.ctx.storage.put("lastAnnounce", now);
					await this.bridge("/run", { cmd: "say " + set.announce, silent: true });
				}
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

