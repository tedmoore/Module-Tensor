PitchShiftMod : MT_Module {

	var <synth, cb;
	*initClass {
		StartUp.defer{
			SynthDef(\pitchShiftMod,{
				arg inBus, outBus, cb, gate = 1, pauseGate = 1;
				var chain, shift;
				shift = In.kr(cb);
				chain = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				chain = PitchShift.ar(chain,0.2,2**(shift/12),0,0.2) * 10.dbamp;
				chain = chain * PauseFreeGate(gate,pauseGate);
				Out.ar(outBus,chain);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,1);

		synth = Synth(\pitchShiftMod,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \shift,
			controlSpec: ControlSpec(-24,24),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb,synth)
		);

		this.finishGUI;

		action.value(this);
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
