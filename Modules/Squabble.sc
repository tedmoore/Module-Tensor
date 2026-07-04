Squabble : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_squabble,{
				arg inBus, outBus, gate = 1, pauseGate = 1, cb;
				var sig, del, maxDelTime = 1;
				var intensity = In.kr(cb);

				intensity = intensity.lag(0.03);
				sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				del = LFDNoise3.ar(intensity*40.dup(ModuleTensor.numChannelsPerBus)).range(0,maxDelTime);
				sig = DelayC.ar(sig,maxDelTime,intensity*del);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate);//,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server);

		synth = Synth(\cm_squabble,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb
		],target);

		this.addSlider(
			label: \intensity,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb,synth)
		);

		this.finishGUI;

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
