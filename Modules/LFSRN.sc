LFSRN : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_LFSRN,{
				arg	outBus,gate = 1,pauseGate = 1,cb;
				var sig, freq, index0, index1;
				# freq, index0, index1 = In.kr(cb,3);
				sig  = LFSRNoise.ar(freq,[index0,index1]);
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,3);

		this.addSlider(\freq,ControlSpec(160,8000,\exp),nil,50,true,synthParamTarget:SynthParamTarget(cb.subBus(0),synth));
		this.addSlider("index0",ControlSpec(1,31,step:1),nil,7,true,synthParamTarget:SynthParamTarget(cb.subBus(1),synth));
		this.addSlider("index1",ControlSpec(1,31,step:1),nil,8,true,synthParamTarget:SynthParamTarget(cb.subBus(2),synth));

		this.finishGUI;

		synth = Synth(\MT_LFSRN,[
			\outBus,outBus_,
			\cb,cb
		],target);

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
