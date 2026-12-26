# Pictures for numpy, by way of the Python that has Pillow (this one is Blender's, which has numpy but no Pillow).
import subprocess, json, numpy as np
PY = '/usr/bin/python3'
def load(path, mode='RGBA'):
    r = subprocess.run([PY, '-c', "import sys;from PIL import Image;i=Image.open(sys.argv[1]).convert(sys.argv[2]);sys.stdout.buffer.write(('%d %d %d\\n'%(i.width,i.height,len(i.getbands()))).encode()+i.tobytes())", path, mode], capture_output=True, check=True).stdout
    n = r.index(b'\n'); w, h, c = map(int, r[:n].split()); return np.frombuffer(r[n + 1:], np.uint8).reshape(h, w, c)
def save(path, a, **o):
    a = np.ascontiguousarray(a, np.uint8); mode = {1: 'L', 2: 'LA', 3: 'RGB', 4: 'RGBA'}[a.shape[2]]
    subprocess.run([PY, '-c', "import sys,json;from PIL import Image;m,w,h,o=json.loads(sys.argv[2]);i=Image.frombytes(m,(w,h),sys.stdin.buffer.read());i=i.convert('RGBA') if m=='LA' else i;i.save(sys.argv[1],**o)", path, json.dumps([mode, a.shape[1], a.shape[0], o])], input=a.tobytes(), check=True)
