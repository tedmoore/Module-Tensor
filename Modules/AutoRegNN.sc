AutoRegNN : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_AutoRegNN,{
				arg inbus, outbus, cb, gate = 1, pauseGate = 1;
				var sig, size, width, epochs, lr1, lr2, ridge, act1, act2, sineFac;

				# lr1, lr2, ridge, act1, act2, sineFac = In.kr(cb,6);

				sig = AutoRegNNFilterLA.ar(
					input: In.ar(inbus,ModuleTensor.numChannelsPerBus),
					size: 11,
					width: 7,
					epochs: 1,
					learnRate1: lr1,
					learnRate2: lr2,
					ridgeLambda: ridge,
					act1: act1,
					act2: act2,
					sineFac: sineFac
				);

				sig = sig * PauseFreeGate(gate,pauseGate);

				Out.ar(outbus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,6);

		synth = Synth(\MT_AutoRegNN,[\inbus,inBus_,\outbus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \lr1,
			controlSpec: ControlSpec(0,2,1),
			action: nil,
			initVal: 0.9,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \lr2,
			controlSpec: ControlSpec(0,2,1),
			action: nil,
			initVal: 0.9,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \ridge,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.01,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \act1,
			controlSpec: ControlSpec(0,1.3,2),
			action: nil,
			initVal: 0.5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.addSlider(
			label: \act2,
			controlSpec: ControlSpec(0,1.3,2),
			action: nil,
			initVal: 0.65,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \sineFac,
			controlSpec: ControlSpec(0,3),
			action: nil,
			initVal: 2.1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(5),synth)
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