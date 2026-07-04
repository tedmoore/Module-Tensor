FeedbackSwell : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\mod_feedbackSwell_2Chan,{
				arg inBus, outBus, cb, gate = 1, pauseGate = 1;
				var input, sig, maxDelay = 0.5, inputGate; // 0.5

				//input = In.ar(inBus,inBus.numChannels);
				input = In.ar(inBus,2);
				inputGate = In.kr(cb);
				input = input * EnvGen.kr(Env.asr(0.03,1,0.03),inputGate);
				//input = Limiter.ar(input,0.1); // remove this

				sig = LocalIn.ar(2);
				sig = 2.collect({
					var c;
					c = DelayL.ar((sig * 0.4) + input, // 0.4
						maxDelay,
						LFDNoise3.kr(1).linlin(-1,1,0,maxDelay); // 0.5 , 0.4
					);
					c;
				});
				sig = LeakDC.ar(sig);
				sig = Limiter.ar(sig,-3.dbamp);
				LocalOut.ar(sig);
				sig = sig * 2.collect({LFDNoise3.kr(1).linlin(-1,1,0,1)});
				sig = sig * 14.dbamp;
				sig = Limiter.ar(sig,-3.dbamp);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate, doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server);

		synth = Synth(\mod_feedbackSwell_2Chan,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb
		],target);


		MT_Toggle(
			this,
			identifier: \inputGate,
			states: [["Closed",Color.white,Color.red],["Open",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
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
