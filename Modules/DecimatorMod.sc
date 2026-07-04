DecimatorMod : MT_Module {

	var cb, synth;

	*initClass {
		StartUp.defer {
			SynthDef(\mod_decimator,{
				arg cb, inBus, outBus, pauseGate = 1, gate = 1;
				var sig, sampleRate, bits;
				sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				# sampleRate, bits = In.kr(cb,2);
				// [sampleRate,bits,sig[0],sig[1]].poll(label:"decimator");
				sig = Decimator.ar(sig,sampleRate,bits);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				// sig.poll(label:"decimator out");
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,2);

		synth = Synth(\mod_decimator,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb
		],target);

		MT_Slider(
			parent: this,
			label: \sampleRate,
			controlSpec: ControlSpec(target.server.sampleRate,100,\exp),
			action: nil,
			initVal: target.server.sampleRate,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(0),synth)
		);

		MT_Slider(
			parent: this,
			label: \bits,
			controlSpec: ControlSpec(8,24),
			action: nil,
			initVal: 24,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(1),synth)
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
