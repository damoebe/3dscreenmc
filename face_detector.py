import cv2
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

    if out.multi_face_landmarks:
        for faceLms in out.multi_face_landmarks:
            nose = faceLms.landmark[1]

            # setpos
            x = nose.x
            y = 1 - nose.y # invert for rotation purpose

    yaw, pitch = x * 180 - 90, y * 180 - 90

    print("!!!" + str(yaw), pitch, flush=True)
