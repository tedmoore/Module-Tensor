SinesFreeze : MT_Module {
	classvar nSines = 100;
	var synth, cb;

	*initClass {
		StartUp.defer {

			SynthDef(\CM_SinesFreeze, {
				arg inBus, outBus, cb, gate = 1, pauseGate = 1;
				var sinefeature, freqs, amps, freeze, dev, sig, decayTime;

				# freeze, dev, decayTime = In.kr(cb,3);

				sinefeature = FluidSineFeature.kr(
					in: In.ar(inBus,ModuleTensor.numChannelsPerBus).sum * ModuleTensor.numChannelsPerBus.reciprocal,
					numPeaks: nSines
				).flat;

				freqs = sinefeature[..(nSines-1)];
				amps = sinefeature[nSines..];

				amps = amps / (ArrayMax.kr(amps.abs)[0] + -130.dbamp);
				amps = amps * -3.dbamp;

				# freqs, amps = Latch.kr([freqs,amps],freeze);

				dev = Latch.kr(dev,1-freeze);

				freqs = freqs * LFDNoise1.kr(3.reciprocal.dup(nSines),dev).midiratio;

				sig = Splay.ar(SinOsc.ar(freqs,Rand(0,2pi),amps).scramble);

				sig = sig * EnvGen.kr(Env.asr(0.03,1,decayTime),freeze);
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,3);

		synth = Synth(\CM_SinesFreeze,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		MT_Toggle(
			parent: this,
			identifier: \freeze,
			states: [["off"],["frozen"]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \dev,
			controlSpec: ControlSpec(0,2),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \decay,
			controlSpec: ControlSpec(0.03,8,\exp),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}