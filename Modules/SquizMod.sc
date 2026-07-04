SquizMod : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_squizMod,{
				arg inBus,outBus,gate = 1, pauseGate = 1, cb;
				var sig;

				var zcs, pitch;

				# zcs, pitch = In.kr(cb,2);

				sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				sig = Squiz.ar(sig,pitch,zcs);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate);//,doneAction:1);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,2);

		synth = Synth(\cm_squizMod,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \pitch,
			controlSpec: ControlSpec(1,11),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \zcs,
			controlSpec: ControlSpec(1,10),
			action: nil,
			initVal: 5,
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
