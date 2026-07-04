Reverser : MT_Module {
	const bufDur = 10;
	var buf0,buf1,buf2,<synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_reverser,{
				arg buf0, buf1, buf2, outBus, inBus, gate = 1, pauseGate = 1, cb;
				var sig, in, env, f = 0.03, dur;
				dur = In.kr(cb);
				in = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				env = Impulse.kr((3*(dur-f)).reciprocal);
				sig = Mix(
					[buf0,buf1,buf2].collect({
						arg b, i;
						var delTime,e,p,c,r;
						delTime = (dur-f) * i;
						e = DelayN.kr(env,19.94,delTime);
						p = EnvGen.ar(Env([0,(dur*SampleRate.ir)-1,0],[dur,0]),e);
						BufWr.ar(in,b,p);
						r = EnvGen.ar(Env([0,(dur*SampleRate.ir)-1,0],[dur,dur]),e);
						c = BufRd.ar(ModuleTensor.numChannelsPerBus,b,r);
						c = c * EnvGen.kr(Env([0,0,1,1,0],[dur,f,dur-(f*2),f]),e);
					});
				);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server);

		buf0 = Buffer.alloc(target.server,bufDur*target.server.sampleRate,ModuleTensor.numChannelsPerBus);
		buf1 = Buffer.alloc(target.server,bufDur*target.server.sampleRate,ModuleTensor.numChannelsPerBus);
		buf2 = Buffer.alloc(target.server,bufDur*target.server.sampleRate,ModuleTensor.numChannelsPerBus);

		synth = Synth(\cm_reverser,[\buf0,buf0,\buf1,buf1,\buf2,buf2,\cb,cb,\inBus,inBus_,\outBus,outBus_],target);

		MT_Slider(
			parent: this,
			label: \dur,
			controlSpec: ControlSpec(0.2,bufDur),
			action: nil,
			initVal: 0.4,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb,synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		synth.set(\gate,0);
		win.close;
		this.removeAssignmentsFromHIDManager;
		cb.free;
		buf0.free;
		buf1.free;
		buf2.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
