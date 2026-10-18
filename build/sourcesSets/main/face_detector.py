import cv2
import math
from screeninfo import get_monitors
import mediapipe as mp

capture = cv2.VideoCapture(0)

w = get_monitors()[0].width
h = get_monitors()[0].height
print("Face-Detection started successfully!")


def get_square_for(x, y, size):
    return [x - size, y + size, x + size, y + size, x + size, y - size, x - size, y - size]  # don't ask me why


mp_face_mesh = mp.solutions.face_mesh.FaceMesh()

while True:
    ret, frame = capture.read()

    if not ret:
        print("capture error!")

    mp_image = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
    out = mp_face_mesh.process(mp_image)
    mp_image = cv2.cvtColor(mp_image, cv2.COLOR_RGB2BGR)

    x, y = 0.0, 0.0 # from 0.0 to 1.0
    face_size = 1
    if out.multi_face_landmarks:
        for faceLms in out.multi_face_landmarks:
            nose = faceLms.landmark[1]

            # setpos
            x = nose.x
            y = 1 - nose.y # invert for rotation purpose

            def get_pt(idx):
                lm = faceLms.landmark[idx]
                return int(lm.x * w), int(lm.y * h)

            p_chin = get_pt(152)
            p_forehead = get_pt(10)
            p_left = get_pt(454)
            p_right = get_pt(234)

            face_height_px = math.dist(p_forehead, p_chin)
            face_width_px = math.dist(p_left, p_right)
            face_size = face_height_px*face_width_px



    print("!!!" + str(x- 0.5), str((y - 0.5)), str(face_size), flush=True)
