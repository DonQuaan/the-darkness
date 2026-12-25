# Client thử có phát ra tiếng thật không: OpenAL ghi mọi tiếng vào /tmp/am.wav, tệp này đo độ lớn của N giây cuối. Chạy TRONG máy client:
#   1. printf '[general]\nfrequency=44100\n[wave]\nfile=/tmp/am.wav\n' > ~/.alsoftrc; trong that.sh thêm export ALSOFT_DRIVERS=wave trước dòng export DUONGHAM_URL
#   2. TAT_CA_ASSETS=1 (cả lúc "thu_client.py tai" lẫn lúc chạy that.sh), nếu không client thử KHÔNG có tiếng gốc của game và đo ra im lặng
#   3. playsound từ server rồi: python3 nghe.py 10      mỗi cặp số là rms/đỉnh của nửa giây (nền 0,00x; tiếng nổ sát tai đỉnh 0,5-0,7)
import struct,sys,os,array,math
f=open("/tmp/am.wav","rb"); h=f.read(200)
i=h.find(b"fmt "); fmt,ch,sr,br,al,bit=struct.unpack("<HHIIHH",h[i+8:i+24]); d=h.find(b"data")+8
if fmt==0xFFFE: fmt=struct.unpack("<H",h[i+32:i+34])[0]
giay=float(sys.argv[1]); n=os.path.getsize("/tmp/am.wav")
print("kieu",fmt,"kenh",ch,"hz",sr,"bit",bit,"dai %.0f s"%((n-d)/br))
f.seek(d+max(0,(n-d)-int(giay*sr)*al)//al*al); b=f.read(); b=b[:len(b)//al*al]
a=array.array({(3,32):"f",(1,16):"h",(1,32):"i"}[(fmt,bit)]); a.frombytes(b); m={"f":1,"h":32768,"i":2**31}[a.typecode]
buoc=sr*ch//2
ra=[]
for k in range(0,len(a)-buoc+1,buoc):
    x=a[k:k+buoc]; ra.append((math.sqrt(sum(v*v for v in x)/buoc)/m, max(abs(v) for v in x)/m))
print("moi nua giay rms/dinh:"," ".join("%.3f/%.2f"%r for r in ra))
