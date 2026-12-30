/**
 * Đường hầm kiểu 2 ("dq2"): một phiên chơi sống qua nhiều WebSocket. Mạng của người chơi khựng thì mod mở WebSocket mới, hai bên đối chiếu
 * số byte đã nhận rồi gửi bù phần thiếu; kết nối TCP tới game giữ nguyên nên game không biết có chuyện gì.
 *
 * Khung nhị phân là byte của Minecraft, y như kiểu cũ. Khung chữ là lời điều khiển, chữ đầu là loại, số là tổng byte tính từ đầu phiên:
 *   client → đây:  h<mã phiên> <đã nhận>   lời chào, khung đầu tiên của mỗi WebSocket
 *                  p<đã nhận>              còn đó không (kèm báo nhận)        a<đã nhận>  báo nhận        x  thoát hẳn
 *   đây → client:  s<đã nhận>              nhận phiên, gửi tiếp từ byte này   q<đã nhận>  trả lời p       a<đã nhận>  báo nhận       x  game đã đóng
 */
export interface Dau {
	send(b: Uint8Array): void;
	/** Chờ tới khi được đọc tiếp từ game (client chậm thì game phải chờ, không dồn vào bộ nhớ ở đây). */
	cho(): Promise<void>;
	dong(): void;
}
/** Phía game của một phiên. */
export interface Noi {
	nhan(b: Uint8Array): void;
	dong(): void;
}

export const KIEU = "dq2";
export const CUA_SO = 1024 * 1024; // byte đã gửi mà client chưa báo nhận; mười người cùng kẹt thì vẫn xa mức 128 MB của Durable Object
const GIU_MS = 30_000; // WebSocket đóng bất thường: giữ phiên chừng này cho client nối lại
const IM_MS = 75_000; // client hỏi thăm mỗi 2 giây: im chừng này là máy họ đã tắt, dù WebSocket chưa đóng
const CHAO_MS = 10_000;
const BAO_NHAN = 32 * 1024;
const MA_PHIEN = /^h([0-9a-f]{32}) (\d{1,15})$/;
const KHONG_CO = 4404; // phiên không còn (Durable Object vừa khởi động lại, hoặc quá hạn giữ)

class Phien implements Dau {
	noi!: Noi;
	private ws: WebSocket | null = null;
	private doan: Uint8Array[] = []; // đã gửi, chưa được báo nhận
	private dau = 0; // vị trí byte đầu tiên trong `doan`
	private cuoi = 0;
	private nhanLen = 0;
	private daBao = 0;
	private het = false; // game đã đóng: chỉ còn chờ client nhận nốt
	private daX = false; // WebSocket này đã nghe báo game đóng
	private hen: ReturnType<typeof setTimeout> | undefined;
	private danhThuc: (() => void) | null = null;
	private lanNghe = Date.now();
	private readonly canh = setInterval(() => { if (Date.now() - this.lanNghe > IM_MS) this.thoat(); }, 15_000);

	constructor(private readonly bo: () => void) {}

	/** false: số client khai không khớp phần còn giữ, không nối tiếp được. */
	gan(ws: WebSocket, daNhan: number): boolean {
		if (daNhan < this.dau || daNhan > this.cuoi) return false;
		const cu = this.ws;
		this.ws = ws;
		this.lanNghe = Date.now();
		this.daX = false;
		clearTimeout(this.hen);
		if (cu) try { cu.close(1012); } catch { /* đã đóng */ }
		this.bot(daNhan);
		this.chu("s" + this.nhanLen);
		this.daBao = this.nhanLen;
		for (const b of this.doan) this.day(b);
		if (this.het) this.ket();
		return true;
	}

	tin(ws: WebSocket, d: string | ArrayBuffer): void {
		if (ws !== this.ws) return; // WebSocket cũ đã bị thay: client sẽ gửi lại phần này ở cái mới
		this.lanNghe = Date.now();
		if (typeof d !== "string") {
			this.nhanLen += d.byteLength;
			if (this.nhanLen - this.daBao >= BAO_NHAN) this.chu("a" + (this.daBao = this.nhanLen));
			this.noi.nhan(new Uint8Array(d));
			return;
		}
		if (d === "x") return this.thoat();
		const so = Number(d.slice(1));
		if (!Number.isSafeInteger(so) || so < 0 || so > this.cuoi) return this.thoat();
		this.bot(so);
		if (d[0] === "p") this.chu("q" + (this.daBao = this.nhanLen));
	}

	/** WebSocket đóng: client tự đóng tử tế thì thôi, còn lại thì chờ nối lại. */
	mat(ws: WebSocket, ma: number): void {
		if (ws !== this.ws) return;
		this.ws = null;
		if (ma === 1000) return this.thoat();
		this.henBo();
	}

	send(b: Uint8Array): void {
		if (!b.length) return;
		this.doan.push(b);
		this.cuoi += b.length;
		this.day(b);
	}

	async cho(): Promise<void> {
		while (this.cuoi - this.dau >= CUA_SO && !this.het) await new Promise<void>((r) => { this.danhThuc = r; });
	}

	/** Game đóng kết nối. Lời đá người chơi có thể còn nằm trên đường: giữ phiên tới khi client nhận đủ. */
	dong(): void {
		if (this.het) return;
		this.het = true;
		this.danhThuc?.();
		this.henBo();
		this.ket();
	}

	private ket(): void {
		if (!this.ws) return;
		if (!this.daX) {
			this.daX = true;
			this.chu("x");
		}
		if (this.doan.length) return;
		try { this.ws?.close(1000); } catch { /* đã đóng */ }
		this.xong();
	}

	private thoat(): void {
		this.het = true;
		this.danhThuc?.();
		const ws = this.ws;
		this.ws = null;
		try { ws?.close(1000); } catch { /* đã đóng */ }
		this.xong();
	}

	private xong(): void {
		clearTimeout(this.hen);
		clearInterval(this.canh);
		this.doan = [];
		this.bo();
		this.noi.dong();
	}

	/** Phiên vừa tạo mà không mở được phía game. */
	huy(): void {
		clearInterval(this.canh);
	}

	private henBo(): void {
		clearTimeout(this.hen);
		this.hen = setTimeout(() => this.thoat(), GIU_MS);
	}

	private bot(toi: number): void {
		let i = 0;
		while (i < this.doan.length && this.dau + this.doan[i]!.length <= toi) this.dau += this.doan[i++]!.length;
		if (i) this.doan.splice(0, i);
		if (toi > this.dau) { // báo nhận giữa một đoạn
			this.doan[0] = this.doan[0]!.subarray(toi - this.dau);
			this.dau = toi;
		}
		if (this.cuoi - this.dau < CUA_SO) {
			this.danhThuc?.();
			this.danhThuc = null;
		}
		if (this.het && !this.doan.length && this.ws) this.ket();
	}

	private day(b: Uint8Array): void {
		try { this.ws?.send(b); } catch { this.hong(); }
	}

	private chu(s: string): void {
		try { this.ws?.send(s); } catch { this.hong(); }
	}

	private hong(): void {
		this.ws = null;
		this.henBo();
	}
}

/** Mọi phiên đang mở. `moNoi` mở phía game cho một phiên mới; null: không nhận thêm người. */
export class SoPhien {
	private so = new Map<string, Phien>();
	/** WebSocket đã nhận mà chưa chào: chưa thuộc phiên nào nên phải đếm riêng. */
	choChao = 0;
	constructor(private readonly moNoi: (dau: Dau) => Noi | null) {}

	/** Nhận một WebSocket vừa accept(). chiCu: chỉ nối tiếp phiên đang có, không mở phiên mới. */
	vao(ws: WebSocket, chiCu = false): void {
		let phien: Phien | null = null, cho = true;
		this.choChao++;
		const hetCho = () => { clearTimeout(cham); if (cho) { cho = false; this.choChao--; } };
		const cham = setTimeout(() => { hetCho(); ws.close(1008); }, CHAO_MS);
		ws.addEventListener("message", (e) => {
			const d = e.data as string | ArrayBuffer;
			if (phien) return phien.tin(ws, d);
			if (!cho) return; // đã bị từ chối
			hetCho();
			const m = typeof d === "string" ? MA_PHIEN.exec(d) : null;
			if (!m) return ws.close(1008);
			phien = this.tim(m[1]!, Number(m[2]), chiCu);
			if (!phien || !phien.gan(ws, Number(m[2]))) {
				phien = null;
				ws.close(KHONG_CO);
			}
		});
		const mat = (ma: number) => { hetCho(); phien?.mat(ws, ma); };
		ws.addEventListener("close", (e) => mat(e.code));
		ws.addEventListener("error", () => mat(1006));
	}

	private tim(ma: string, daNhan: number, chiCu: boolean): Phien | null {
		const co = this.so.get(ma);
		if (co || daNhan > 0 || chiCu) return co ?? null;
		const moi = new Phien(() => this.so.delete(ma));
		const noi = this.moNoi(moi);
		if (!noi) {
			moi.huy();
			return null;
		}
		moi.noi = noi;
		this.so.set(ma, moi);
		return moi;
	}
}
