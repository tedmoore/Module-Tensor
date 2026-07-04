WaveLossMod : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_waveloss,{
				arg inBus, outBus, pauseGate = 1, gate = 1, cb;
				var sig, drop, mode;

				// var drop = 50, mode = 2;

				# drop, mode = In.kr(cb,2);

				sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				sig = WaveLoss.ar(sig,drop,1000,(mode * -1) + 2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,2);

		synth = Synth(\cm_waveloss,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		MT_Toggle(
			parent: this,
			identifier: \mode,
			states: [["Random"],["Even"]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \drop,
			controlSpec: ControlSpec(0,999),
			action: nil,
			initVal: 20,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.finishGUI;

		action.value(this);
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
