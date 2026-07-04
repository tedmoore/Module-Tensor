FilterGlitch : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_filterGlitch,{
				arg gate = 1, pauseGate = 1, outBus, cb;
				var sig, freq, pan, slope;
				var param0, param1, param2;
				# param0, param1, param2 = In.kr(cb,3);
				sig = Dust.ar(param0.linlin(0,1,0,60).dup);
				freq = TExpRand.ar(1,param1.linexp(0,1,1,20000),sig);
				sig = sig + LocalIn.ar(2);
				sig = MoogFF.ar(sig,freq,3.9,Impulse.ar(3.reciprocal));
				sig = sig.tanh;
				LocalOut.ar(sig.reverse * param2.linlin(0,1,0,20).dbamp);
				sig = LeakDC.ar(sig);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,3);

		synth = Synth(\cm_filterGlitch,[\outBus,outBus_,\cb,cb],target);

		3.do{
			arg i;
			this.addSlider(
				label: "param%".format(i).asSymbol,
				controlSpec: nil.asSpec,
				action: nil,
				initVal: 0,
				initAction: true,
				synthParamTarget: SynthParamTarget(cb.subBus(i),synth)
			);
		};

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
