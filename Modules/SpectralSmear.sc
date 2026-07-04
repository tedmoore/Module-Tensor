SpectralSmear : MT_Module {
	const nSines = 100;
	var synth,group,cbfa;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_SpectralSmear_Analysis,{
				arg inBus, cbfa;
				var in = In.ar(inBus,2).sum;
				var sinefeature;
				sinefeature = FluidSineFeature.kr(in:in,numPeaks:nSines).flat;
				Out.kr(cbfa,sinefeature);
			}).add;

			SynthDef(\MT_SpectralSmear_Play,{
				arg cbfa, outBus, freqMul = 1, cb, gate = 1, pauseGate = 1, dur, devMax;
				var sinefeature = In.kr(cbfa,nSines*2);
				var freqs, amps, sig, dev, env;

				sinefeature = Latch.kr(sinefeature,1);

				freqs = sinefeature[..(nSines-1)];
				amps = sinefeature[nSines..];
				amps = amps / (ArrayMax.kr(amps.abs)[0] + -130.dbamp);

				amps = amps * LFNoise1.kr(1.dup(nSines)).range(-3,0).dbamp;

				dev = EnvGen.kr(Env([0,0,1],[dur*0.2,dur*0.8],[\lin,2]));
				env = EnvGen.kr(Env([0,1,1,0],[dur*0.15,dur*0.6,dur*0.25],-4),doneAction:2);

				freqs = freqs * freqMul * Array.fill(nSines,{
					var freqDev;
					freqDev = pow(dev,1.5) * LFNoise1.kr(0.015 * dev,devMax);
					pow(2,freqDev/12) * LFNoise1.kr(10,1-0.05.midiratio,1);
				});

				sig = SinOsc.ar(freqs,Rand(0,2pi),amps).scramble;
				sig = Splay.ar(sig);

				sig = sig * env * 7.dbamp;
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);

				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		group = Group(target);
		cbfa = Bus.control(target.server,nSines*2);

		synth = Synth(\MT_SpectralSmear_Analysis,[\inBus,inBus_,\cbfa,cbfa],group);

		["1/4","1/2","3/4","1","5/4","3/2","7/8","2","9/8","10/8","11/8"].do{
			arg ratio;
			MT_Button(
				parent: this,
				identifier: "freqRatio=%".format(ratio).asSymbol,
				state: [ratio],
				action: {
					Synth(\MT_SpectralSmear_Play,[
						\cbfa,cbfa,
						\outBus,outBus_,
						\freqMul,ratio.interpret,
						\dur,saveItems[\dur].value,
						\devMax,saveItems[\devMax].value
					],group);
				}
			);
		};

		this.addSlider(
			label: \dur,
			controlSpec: ControlSpec(5,20),
			action: {},
			initVal: 20
		);

		this.addSlider(
			label: \devMax,
			controlSpec: ControlSpec(0,24),
			action: {},
			initVal: 24
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		win.close;
		group.set(\gate,0);
		cbfa.free;
		AppClock.sched(0.1,{
			group.free;
			nil;
		});
	}

	run {
		arg bool;
		if(bool){ group.run(true) };
		group.set(\pauseGate,bool.asInteger);
	}
}
