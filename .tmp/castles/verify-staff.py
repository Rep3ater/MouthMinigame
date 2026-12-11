import socket,struct,time,re
from pathlib import Path
stage=Path('.tmp/castles/stage.txt').read_text().strip()
def read(s,n):
 b=b''
 while len(b)<n:
  k=s.recv(n-len(b))
  if not k: raise EOFError()
  b+=k
 return b
def rpc(s,t,msg):
 b=struct.pack('<ii',1,t)+msg.encode()+b'\0\0';s.sendall(struct.pack('<i',len(b))+b)
 n=struct.unpack('<i',read(s,4))[0]
 return read(s,n)[8:-2].decode('utf8','replace')
for i in range(40):
 try:
  s=socket.create_connection(('127.0.0.1',25792),1); break
 except OSError: time.sleep(1)
else: raise SystemExit('test server unavailable')
with s:
 s.settimeout(30)
 rpc(s,3,'castles-local-validation')
 for name,x,z in [('asmoday',8,8),('purson',152,8),('beleth',8,152),('baal',152,152)]:
  print(rpc(s,2,f'forceload add {x-48} {z-48} {x+48} {z+48}'),flush=True)
  time.sleep(2)
  print(rpc(s,2,f'place structure kingsrequiem:{name}_castle {x} 62 {z}'),flush=True)
  for typ in ('knight','maid'):
   print(rpc(s,2,f'data get entity @e[type=kingsrequiem:{typ},x={x},y=62,z={z},distance=..60,limit=1] NpcSkin'),flush=True)
 print(rpc(s,2,'save-all flush'),flush=True)
 print(rpc(s,2,'stop'),flush=True)
