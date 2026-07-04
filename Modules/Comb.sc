Comb : MT_Module {
	classvar maxDel = 3;
	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_comb,{
				arg inBus, outBus, gate = 1, pauseGate = 1, cb;//delayTime = 1, decayTime = 0.1;
				var sig, delayTime, decayTime;

				# delayTime, decayTime = In.kr(cb,2);

				sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				sig = CombC.ar(sig,maxDel,delayTime.lag(0.03),decayTime.lag(0.03));
				sig = Compander.ar(sig,sig,-10.dbamp,1,4.reciprocal);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,2);

		synth = Synth(\cm_comb,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \delayTime,
			controlSpec: ControlSpec(0.001,maxDel,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \fund,
			controlSpec: ControlSpec(maxDel.reciprocal,1000,\exp),
			action: {
				arg sl;
				saveItems[\delayTime].valueAction_(sl.value.reciprocal);
			},
			initVal: 100,
			initAction: true,
			synthParamTarget: SynthParamTarget()
		);

		this.addSlider(
			label: \decayTime,
			controlSpec: ControlSpec(0.01,10,\exp),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		cb.free;
		synth.set(\gate,0);
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
