"""Windows 부팅 화면 스타일의 원형 점 스피너 애니메이션(API 요청 중 로딩 표시)을 만든다.

사용법 (src/frontend 폴더에서 실행, Pillow 필요: pip install pillow)
    python tools/make_loading_image.py                     # → src/assets/images/loading.webp (96px)
    python tools/make_loading_image.py preview.webp 240    # 크게 미리보기

- 점 5개가 원을 따라 돈다. 아래쪽에서는 빠르고 위쪽에서는 느려(θ = 2πu + k·sin 2πu)
  위에서 점들이 뭉쳤다가 아래로 떨어지며 흩어진다.
- 점마다 시간 차를 두고, 앞선 점일수록 진하고 크게 그려 꼬리가 생기게 한다.
- 한 바퀴가 그대로 이어지는 반복 애니메이션이다. (첫 프레임과 마지막 다음 프레임이 같다)
- 4배로 크게 그린 뒤 줄여 가장자리를 부드럽게 한다.
- 배경은 투명이다. 로딩 카드 배경(--surface)이 라이트·다크 모드마다 달라 흰 배경이면 다크 모드에서 흰 사각형으로 보인다.
- 형식은 움직이는 WebP(무손실)다. GIF 의 투명은 "투명/불투명" 두 가지뿐이라 부드러운 가장자리가 특정 배경색과
  섞여 저장되고, 다른 배경에서는 테두리(halo)가 보인다. WebP 는 픽셀마다 투명도(알파)를 가져 어느 배경에서도 깨끗하다.
  같은 내용의 APNG(움직이는 PNG)보다 파일이 작다. (약 90KB / APNG 약 145KB, Chrome·Edge·Firefox·Safari 14+ 지원)
- 점 색은 라이트(흰 카드)·다크(짙은 카드) 양쪽에서 잘 보이도록 강조색보다 한 단계 밝은 청록을 쓴다.
"""
import math
import sys
from PIL import Image, ImageDraw

SIZE = int(sys.argv[2]) if len(sys.argv) > 2 else 96   # 출력 크기 (px)
OUT = sys.argv[1] if len(sys.argv) > 1 else 'src/assets/images/loading.webp'
SS = 4                      # 슈퍼샘플링 배율
FRAMES = 60                 # 한 바퀴 프레임 수
DELAY_MS = 30               # 프레임 간격 → 한 바퀴 1.8초
DOTS = 5
STAGGER = 0.07             # 점 사이 시간 차 (한 바퀴 대비)
K = 0.5                    # 속도 차이 (0: 등속, 1 에 가까울수록 위에서 오래 머문다)

# 앞선 점(진한 청록) → 꼬리(밝은 청록) 그라데이션. 라이트 --accent #0e5f73 과 다크 --accent #2a8ba3 사이의 색이다.
HEAD = (27, 128, 151)
TAIL = (102, 194, 210)

def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))

def frame(f):
    s = SIZE * SS
    img = Image.new('RGBA', (s, s), (0, 0, 0, 0))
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
        d.ellipse((x - r, y - r, x + r, y + r), fill=lerp(HEAD, TAIL, t) + (255,))
    return img.resize((SIZE, SIZE), Image.LANCZOS)

frames = [frame(f) for f in range(FRAMES)]
# 무손실(lossless) : 점 가장자리의 반투명 픽셀을 그대로 보존한다. 프레임마다 전체를 다시 그린다.
frames[0].save(OUT, format='WEBP', save_all=True, append_images=frames[1:], duration=DELAY_MS, loop=0,
               lossless=True, method=6)
print(OUT)
