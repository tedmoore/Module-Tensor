SimpleFM : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_simpleFM,{
				arg	outBus,gate = 1,pauseGate = 1,cb;
				var car, mod;
				var cFreq, detune, mFreq, index;

				# cFreq, mFreq, index, detune = In.kr(cb,4);

				// don't always go to the same pitches in the same place on the pad.
				cFreq = cFreq * LFDNoise0.kr(8.reciprocal,3).midiratio;
				mFreq = cFreq * LFDNoise0.kr(7.reciprocal,3).midiratio;

				mFreq = Lag.kr(mFreq);
				mod = SinOsc.ar(mFreq);
				car = SinOsc.ar([cFreq + detune, cFreq - detune] * 2.pow(mod * index));
				Out.ar(outBus,car);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,4);

		this.addSlider(
			label: \CarFreq,
			controlSpec: ControlSpec("Ab 0".namecps,"Ab 4".namecps,\exp),
			action: nil,
			initVal: "Ab 0".namecps,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \ModFreq,
			controlSpec: ControlSpec("Ab 0".namecps,"Ab 4".namecps,\exp),
			action: nil,
			initVal: 50,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \Index,
			controlSpec: ControlSpec(0,6),
			action: nil,
			initVal: 7,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \Detune,
			controlSpec: ControlSpec(0,10),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.finishGUI;

		synth = Synth(\cm_simpleFM,[
			\outBus,outBus_,
			\cb,cb
		],target);

		action.(this);
	}

	free {
		synth.set(\gate,0);
		win.close;
		this.removeAssignmentsFromHIDManager;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
