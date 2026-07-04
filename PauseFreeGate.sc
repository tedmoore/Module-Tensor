PauseFreeGate {
	*new {
		arg gate, pauseGate;
		var sig = EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
		sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
		^sig;
	}
}