MiMuMod : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_MiMuMod,{
				arg inBus, outBus, cb, gate = 1, pauseGate = 1;
				var in = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				var gain = In.kr(cb);
				var sig = MiMu.ar(in,gain.dbamp) * (gain * 0.1).dbamp.reciprocal();
				sig = SelectX.ar((gain > 0).lag(0.3),[in,sig]);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server);

		synth = Synth(\MT_MiMuMod,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \Gain,
			controlSpec: ControlSpec(0,40),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb,synth)
		);

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}