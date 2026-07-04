TptFdbk : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_feedback_4Chan,{
				arg inBus, outBus, gate = 1, pauseGate = 1, cb;
				var in, sig, amCoef, amount = 0.99;
				var hpfreq = In.kr(cb);

				in = HPF.ar(In.ar(inBus,ModuleTensor.numChannelsPerBus), hpfreq)*5;

				amCoef = 2*amount/(1-amount);
				sig = MidEQ.ar(
					LPF.ar((1+amCoef)*in/(1+(amCoef*in.abs)),[3800, 3900])*0.5,
					120,
					0.7,
					8
				);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server);

		synth = Synth(\cm_feedback_4Chan,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \hpfreq,
			controlSpec: \freq.asSpec,
			action: {
				arg sl;
				cb.setAt(0,sl.value);
				// synth.set(\hpfreq,sl.value);
			},
			initVal: 400,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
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
