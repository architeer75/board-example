"""Windows 부팅 화면 스타일의 원형 점 스피너 GIF(API 요청 중 로딩 표시)를 만든다.

사용법 (src/frontend 폴더에서 실행, Pillow 필요: pip install pillow)
    python tools/make_loading_gif.py                      # → src/assets/images/loading.gif (96px)
    python tools/make_loading_gif.py preview.gif 240      # 크게 미리보기

- 점 5개가 원을 따라 돈다. 아래쪽에서는 빠르고 위쪽에서는 느려(θ = 2πu + k·sin 2πu)
  위에서 점들이 뭉쳤다가 아래로 떨어지며 흩어진다.
- 점마다 시간 차를 두고, 앞선 점일수록 진하고 크게 그려 꼬리가 생기게 한다.
- 한 바퀴가 그대로 이어지는 반복 애니메이션이다. (첫 프레임과 마지막 다음 프레임이 같다)
- 4배로 크게 그린 뒤 줄여 가장자리를 부드럽게 하고, 배경은 흰색(로딩 카드 배경)이다.
"""
import math
import sys
from PIL import Image, ImageDraw

SIZE = int(sys.argv[2]) if len(sys.argv) > 2 else 96   # 출력 크기 (px)
OUT = sys.argv[1] if len(sys.argv) > 1 else 'src/assets/images/loading.gif'
SS = 4                      # 슈퍼샘플링 배율
FRAMES = 60                 # 한 바퀴 프레임 수
DELAY_MS = 30               # 프레임 간격 → 한 바퀴 1.8초
DOTS = 5
STAGGER = 0.07             # 점 사이 시간 차 (한 바퀴 대비)
K = 0.5                    # 속도 차이 (0: 등속, 1 에 가까울수록 위에서 오래 머문다)

BG = (255, 255, 255)
# 사이트 강조색(--accent #0e5f73)에서 밝은 청록으로 이어지는 그라데이션
HEAD = (14, 95, 115)
TAIL = (79, 184, 201)

def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))

def frame(f):
    s = SIZE * SS
    img = Image.new('RGB', (s, s), BG)
    d = ImageDraw.Draw(img)
    cx = cy = s / 2
    radius = s * 0.36
    for i in range(DOTS):
        u = (f / FRAMES - i * STAGGER) % 1.0
        theta = 2 * math.pi * u + K * math.sin(2 * math.pi * u)   # 0 = 아래쪽
        x = cx - radius * math.sin(theta)                           # 시계 방향
        y = cy + radius * math.cos(theta)
        t = i / (DOTS - 1)
        r = s * (0.075 - 0.022 * t)
        d.ellipse((x - r, y - r, x + r, y + r), fill=lerp(HEAD, TAIL, t))
    return img.resize((SIZE, SIZE), Image.LANCZOS)

frames = [frame(f) for f in range(FRAMES)]
# 고정 팔레트 : 흰색 + 점 색마다 흰색→점 색 12단계(가장자리 안티에일리어싱용). 모든 프레임이 같은 팔레트를 써 깜빡이지 않는다.
colors = [BG]
for i in range(DOTS):
    dot = lerp(HEAD, TAIL, i / (DOTS - 1))
    colors += [lerp(BG, dot, n / 12) for n in range(1, 13)]
flat = [c for rgb in colors for c in rgb]
pal = Image.new('P', (1, 1))
pal.putpalette(flat + [0] * (768 - len(flat)))
q = [f.quantize(palette=pal, dither=Image.Dither.NONE) for f in frames]
q[0].save(OUT, save_all=True, append_images=q[1:], duration=DELAY_MS, loop=0, optimize=False, disposal=1)
print(OUT, len(colors), 'colors')
