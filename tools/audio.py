"""Generate the original chiptune loop and one-shot game cues. Python 3 standard library."""
import math as m
import random
import wave
import array
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "app/src/main"
rate = 22050
rng = random.Random(10)


def save(path, samples):
    with wave.open(str(path), 'wb') as f:
        f.setparams((1, 2, rate, 0, 'NONE', 'not compressed'))
        f.writeframes(array.array('h', (int(max(-1, min(1, s))*30000) for s in samples)).tobytes())


def tone(duration, start, end, noise=0, shape=0):
    phase = 0
    count = int(rate*duration)
    for i in range(count):
        p = i/count
        phase += (start+(end-start)*p)/rate
        sine = m.sin(phase*m.tau)
        pulse = (1 if sine>0 else -1) if shape else sine
        yield (pulse*(1-noise)+rng.uniform(-1,1)*noise)*min(i/90,1)*(1-p)**1.65


def cue(name, notes):
    save(root / ('assets/sound/'+name+'.wav'), (s for n in notes for s in tone(*n)))


cue('fire', [(.07,1070,265)])
cue('click', [(.06,550,810),(.07,890,890)])
cue('hit', [(.05,290,140,.45)])
cue('pop', [(.16,195,30,.57)])
cue('boom', [(.46,143,20,.69)])
cue('cannon', [(.21,200,33,.28)])
cue('hurt', [(.09,310,140,.25,1),(.18,195,89,.26,1)])
cue('pickup', [(.08,n,n,0,1) for n in (659,880,1109,1318)])
cue('start', [(.095,n,n,0,1) for n in (392,523,659,784,1046)])
cue('over', [(.21,n,n*.89,0,1) for n in (523,494,392,330,262,196)])

# Eight measures of syncopated lead, arpeggio, bass and percussion.
beat = rate//5
track = [0.0]*(beat*128)
chords = [(60,64,67),(55,59,62),(57,60,64),(53,57,60),
          (60,64,67),(52,55,59),(53,57,60),(55,59,62)]
melody = [[72,0,76,79,0,76,0,74],[71,74,79,0,81,79,0,74],
          [76,0,81,84,0,83,81,79],[77,76,72,0,69,0,72,74],
          [76,79,84,0,83,79,76,0],[71,74,76,79,0,71,74,76],
          [77,81,84,0,81,77,76,72],[74,0,79,74,71,0,67,71]]


def mix(index, data, volume):
    for i, s in enumerate(data):
        track[(index*beat+i)%len(track)] += s*volume


def note(index, pitch, duration, volume, pulse=0):
    hz = 440*2**((pitch-69)/12)
    mix(index, tone(duration,hz,hz,0,pulse), volume)


for i in range(128):
    bar = (i//8)%8
    triad = chords[bar]
    if i%2 == 0:
        note(i, triad[0]-24+(7 if i%8==6 else 0),.37,.36)
    note(i, triad[(0,1,2,1)[i%4]]+12,.22,.09,1)
    pitch = melody[bar][i%8]
    if pitch:
        note(i,pitch+(12 if i>=64 else 0),.37,.13,1)
    if i%4==0:
        mix(i,tone(.17,175,31),.35)
    if i%4==2:
        mix(i,tone(.12,160,85,.75),.18)
    if i%2==1:
        mix(i,tone(.06,150,80,1),.09)
save(root/'res/raw/flight.wav', track)

cue('level', [(.085,n,n*1.02,0,1) for n in (523,784,1046,1318,1568)])
cue('chain', [(.07,n,n*1.04) for n in (880,1175,1760)])
cue('warning', [(.38,300,655,0,1),(.38,300,655,0,1)])
cue('lock', [(1.0,240,1410,.04)])
cue('beam', [(.58,840,38,.36,1)])
cue('victory', [(.12,n,n,0,1) for n in (523,659,784,1046,784,1046,1318,1568)])

# Separate minor-key, faster pulse for the boss. Both loops have beat-aligned tails.
beat = rate//6
track = [0.0]*(beat*96)
for i in range(96):
    root_note = [50, 46, 48, 45, 50, 53, 46, 45, 50, 48, 46, 45][i//8]
    third = 3 if root_note == 50 else 4
    pattern = [12,19,24,19,12,12+third,19,24]
    note(i, root_note + pattern[i%8], .17, .075, 1)
    if i%2 == 0 or i%8 == 7:
        note(i,root_note-12,.29,.35)
        note(i,root_note,.26,.075,1)
    if i%8 in (0,3,5):
        note(i,root_note+[24,0,0,31,0,24+third,0,0][i%8],.31,.14,1)
    if i%4 == 0:
        mix(i,tone(.14,185,32),.4)
    if i%4 == 2:
        mix(i,tone(.105,205,76,.71),.23)
    if i%2:
        mix(i,tone(.055,160,80,1),.09)
save(root/'res/raw/falcon.wav',track)
